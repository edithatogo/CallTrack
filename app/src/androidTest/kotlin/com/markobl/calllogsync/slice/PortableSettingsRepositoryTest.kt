// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.test.platform.app.InstrumentationRegistry
import com.markobl.calllogsync.settings.AutomaticSettings
import com.markobl.calllogsync.settings.CalendarRoute
import com.markobl.calllogsync.settings.CallTrackSettings
import com.markobl.calllogsync.settings.ExecutionStatus
import com.markobl.calllogsync.settings.RoutingPolicy
import com.markobl.calllogsync.settings.SavedJournalFilter
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PortableSettingsRepositoryTest {
    private var ownedDirectory: File? = null

    @Before
    fun createOwnedDirectory() {
        check(Build.HARDWARE == "ranchu") { "Settings restore fixture requires an emulator" }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = File(context.cacheDir, "portable-settings-${UUID.randomUUID()}")
        check(directory.mkdir()) { "Could not create owned settings fixture directory" }
        ownedDirectory = directory
    }

    @After
    fun removeOwnedDirectory() {
        ownedDirectory?.let { directory ->
            assertTrue("Owned settings fixture cleanup failed", directory.deleteRecursively())
        }
        ownedDirectory = null
    }

    @Test
    fun importsOneAtomicBatchAndPreservesAllOtherKnownAndUnknownSettings() = runBlocking {
        for (enabled in listOf(false, true)) {
            PortableSettingsFixture(newFile()).use { fixture ->
                val existing = preset(2).copy(source = CallRecord.PHONE)
                val known = sentinel(enabled).withPresets(listOf(existing))
                val existingBytes = known.getSavedJournalFilters(0).toByteArray() + unknownField()
                val initial =
                    known
                        .toBuilder()
                        .setSavedJournalFilters(0, SavedJournalFilter.parseFrom(existingBytes))
                        .build()
                fixture.seed(initial)
                val writes = fixture.writes.get()
                val result = fixture.repository.restore(listOf(preset(3), preset(1)))
                assertEquals(PortableSettingsRestoreResult(2, 0, 0), result)
                assertEquals(writes + 1, fixture.writes.get())
                assertEquals(listOf(preset(1), existing, preset(3)), fixture.repository.snapshot())
                val after = fixture.disk()
                assertArrayEquals(withoutPresets(initial), withoutPresets(after))
                assertArrayEquals(
                    existingBytes,
                    after.savedJournalFiltersList.single { it.slot == 2 }.toByteArray(),
                )
                assertEquals(enabled, after.automatic.enabled)
            }
        }
    }

    @Test
    fun repeatedImportsKeepIdenticalAndConflictingSlotsWithoutRewritingThem() = runBlocking {
        PortableSettingsFixture(newFile()).use { fixture ->
            val existing = preset(2).copy(source = CallRecord.PHONE)
            fixture.seed(sentinel(false).withPresets(listOf(preset(1), existing)))
            val incoming = listOf(preset(3), preset(2), preset(1))
            assertEquals(
                PortableSettingsRestoreResult(1, 1, 1),
                fixture.repository.restore(incoming),
            )
            val bytes = fixture.file.readBytes()
            val writes = fixture.writes.get()
            assertEquals(
                PortableSettingsRestoreResult(0, 2, 1),
                fixture.repository.restore(incoming),
            )
            assertEquals(writes, fixture.writes.get())
            assertArrayEquals(bytes, fixture.file.readBytes())
            assertEquals(listOf(preset(1), existing, preset(3)), fixture.repository.snapshot())
        }
    }

    @Test
    fun currentSlotCreatedAfterPreviewWinsWhenRestoreCommits() = runBlocking {
        PortableSettingsFixture(newFile()).use { fixture ->
            fixture.seed(sentinel(false))
            assertTrue(fixture.repository.snapshot().isEmpty())
            val changed = preset(1).copy(date = JournalDatePreset.MONTH)
            AndroidJournalPresetStore(fixture.settings).update(1, null, changed)
            assertEquals(
                PortableSettingsRestoreResult(0, 0, 1),
                fixture.repository.restore(listOf(preset(1))),
            )
            assertEquals(listOf(changed), fixture.repository.snapshot())
        }
    }

    @Test
    fun freezesTheSelectedBatchBeforeWaitingForTheDataStoreTransaction() = runBlocking {
        PortableSettingsFixture(newFile()).use { fixture ->
            fixture.seed(sentinel(false))
            val entered = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            val blockingUpdate = async {
                fixture.raw.updateData { current ->
                    entered.complete(Unit)
                    release.await()
                    current
                }
            }
            entered.await()
            val selected = mutableListOf(preset(1))
            val restoring =
                async(start = CoroutineStart.UNDISPATCHED) {
                    fixture.repository.restore(selected)
                }
            try {
                selected.clear()
                selected.add(preset(3))
            } finally {
                release.complete(Unit)
            }
            blockingUpdate.await()
            assertEquals(PortableSettingsRestoreResult(1, 0, 0), restoring.await())
            assertEquals(listOf(preset(1)), fixture.repository.snapshot())
        }
    }

    @Test
    fun rejectsAnInvalidBatchBeforeCallingDataStore() = runBlocking {
        PortableSettingsFixture(newFile()).use { fixture ->
            fixture.seed(sentinel(false))
            val bytes = fixture.file.readBytes()
            val updates = fixture.updates.get()
            for (invalid in
                listOf(
                    listOf(preset(1), preset(1)),
                    listOf(preset(1), preset(1).copy(source = CallRecord.PHONE)),
                    List(4) { preset(1) },
                )) {
                val failure = runCatching { fixture.repository.restore(invalid) }.exceptionOrNull()
                assertTrue(failure is IllegalArgumentException)
                assertEquals(updates, fixture.updates.get())
                assertArrayEquals(bytes, fixture.file.readBytes())
            }
            assertEquals(
                PortableSettingsRestoreResult(0, 0, 0),
                fixture.repository.restore(emptyList()),
            )
            assertEquals(updates, fixture.updates.get())
            assertArrayEquals(bytes, fixture.file.readBytes())
        }
    }

    @Test
    fun serializerFailuresLeaveTheWholeBatchAndOtherSettingsUnchangedAcrossReopen() = runBlocking {
        for (failure in PortableSettingsFixture.Failure.entries) {
            val file = newFile()
            val initial = sentinel(false).withPresets(listOf(preset(2)))
            PortableSettingsFixture(file).use { fixture ->
                fixture.seed(initial)
                val bytes = file.readBytes()
                fixture.failure = failure
                val error = runCatching {
                    fixture.repository.restore(listOf(preset(1), preset(3)))
                }
                    .exceptionOrNull()
                assertTrue(error is IOException)
                assertArrayEquals(bytes, file.readBytes())
                assertEquals(listOf(preset(2)), fixture.repository.snapshot())
                fixture.failure = null
            }
            PortableSettingsFixture(file).use { reopened ->
                assertEquals(listOf(preset(2)), reopened.repository.snapshot())
                assertArrayEquals(initial.toByteArray(), reopened.disk().toByteArray())
                assertEquals(
                    PortableSettingsRestoreResult(2, 0, 0),
                    reopened.repository.restore(listOf(preset(1), preset(3))),
                )
                assertEquals(
                    listOf(preset(1), preset(2), preset(3)),
                    reopened.repository.snapshot(),
                )
            }
        }
    }

    private fun newFile(): File =
        File.createTempFile("settings-", ".pb", checkNotNull(ownedDirectory))

    private fun withoutPresets(settings: CallTrackSettings): ByteArray =
        settings.toBuilder().clearSavedJournalFilters().build().toByteArray()

    private fun preset(slot: Int) =
        JournalSavedPreset(slot, JournalDatePreset.WEEK, null, true, false, true, false)

    private fun sentinel(enabled: Boolean): CallTrackSettings {
        val policy =
            RoutingPolicy.newBuilder()
                .setVersion(1)
                .setSchedule("synthetic-schedule")
                .setCallerDetails("synthetic-details")
                .setMinimumSeconds(30)
                .setExcludeHidden(true)
                .addExcludedNumbers("+15550000000")
                .build()
        val route =
            CalendarRoute.newBuilder()
                .setCalendar(7)
                .addSources(CallRecord.PHONE)
                .setBinding("a".repeat(64))
                .setPolicy(policy)
                .build()
        val automatic =
            AutomaticSettings.newBuilder()
                .setGeneration(8)
                .setEnabled(enabled)
                .addDestinations(route)
                .setTimezone("UTC")
                .setStart(1_000)
                .setIncoming(true)
                .setOutgoing(false)
                .setMissed(true)
                .build()
        val execution =
            ExecutionStatus.newBuilder()
                .setGeneration(8)
                .setAt(2_000)
                .setToken("synthetic-status")
                .setCode("COMPLETE")
                .setDelivered(2)
                .setReview(1)
                .setFailures(3)
                .build()
        val settings =
            CallTrackSettings.newBuilder()
                .setSelectedCalendar(7)
                .setSourceNamespace("synthetic-installation")
                .setAutomatic(automatic)
                .setExecution(execution)
                .build()
        // Unknown protobuf field 99 must survive the preserving builder update too.
        return CallTrackSettings.parseFrom(settings.toByteArray() + unknownField())
    }

    private fun unknownField() = byteArrayOf(0x9a.toByte(), 0x06, 0x03, 0x01, 0x02, 0x03)
}

private class PortableSettingsFixture(val file: File) : AutoCloseable {
    enum class Failure {
        BEFORE_WRITE,
        AFTER_SERIALIZATION,
    }

    val writes = AtomicInteger()
    val updates = AtomicInteger()

    @Volatile var failure: Failure? = null

    private val job = SupervisorJob()
    val raw =
        DataStoreFactory.create(
            serializer =
                object : Serializer<CallTrackSettings> by SettingsSerializer {
                    override suspend fun writeTo(t: CallTrackSettings, output: OutputStream) {
                        writes.incrementAndGet()
                        if (failure == Failure.BEFORE_WRITE) throw IOException("Synthetic failure")
                        SettingsSerializer.writeTo(t, output)
                        if (failure == Failure.AFTER_SERIALIZATION) {
                            throw IOException("Synthetic interrupted serialization")
                        }
                    }
                },
            scope = CoroutineScope(Dispatchers.IO + job),
            produceFile = { file },
        )
    val settings =
        AndroidSettingsStore(
            object : DataStore<CallTrackSettings> by raw {
                override suspend fun updateData(
                    transform: suspend (t: CallTrackSettings) -> CallTrackSettings,
                ): CallTrackSettings {
                    updates.incrementAndGet()
                    return raw.updateData(transform)
                }
            },
        )
    val repository = AndroidPortableSettingsRepository(settings)

    suspend fun seed(settings: CallTrackSettings) {
        raw.updateData { settings }
        raw.data.first()
    }

    fun disk(): CallTrackSettings = file.inputStream().use { CallTrackSettings.parseFrom(it) }

    override fun close() {
        runBlocking { job.cancelAndJoin() }
    }
}

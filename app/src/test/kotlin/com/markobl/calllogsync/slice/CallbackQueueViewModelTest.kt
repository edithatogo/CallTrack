// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.markobl.calllogsync.R
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CallbackQueueViewModelTest {
    @Test
    fun creatingFromANoteRequiresExplicitSaveAndDoesNotCopyANameOrNumber() = runTest {
        val fixture = CallbackTestFixture()
        val note = UUID.randomUUID().toString()
        withModel(fixture) { model ->
            model.act(CallbackAction.NEW, null, note)
            val draft = requireNotNull(model.uiState.value.draft)
            assertEquals(note, draft.annotationId)
            assertEquals("", draft.label)
            assertEquals("", draft.number)
            assertFalse(draft.reminderEnabled)
            assertTrue(fixture.store.records.isEmpty())
            model.draft(draft.copy(label = "Synthetic callback"))
            model.act(CallbackAction.SAVE, null, note)
            runCurrent()
            assertEquals(note, fixture.store.records.values.single().annotationId)
            assertNull(fixture.store.records.values.single().number)
            assertFalse(fixture.store.records.values.single().reminderEnabled)
        }
    }

    @Test
    fun cancellingAnUnsavedDraftLeavesNoDurableRow() = runTest {
        val fixture = CallbackTestFixture()
        withModel(fixture) { model ->
            model.act(CallbackAction.NEW, null, null)
            model.draft(requireNotNull(model.uiState.value.draft).copy(label = "Discard"))
            model.act(CallbackAction.CANCEL, null, null)
            runCurrent()
            assertNull(model.uiState.value.draft)
            assertTrue(fixture.store.records.isEmpty())
            assertTrue(fixture.scheduler.scheduled.isEmpty())
        }
    }

    @Test
    fun aConcurrentRevisionKeepsTheEditorsDraftAndReportsConflict() = runTest {
        val fixture = CallbackTestFixture()
        fixture.coordinator.save(fixture.draft(false), null)
        val original = fixture.store.records.values.single()
        withModel(fixture) { model ->
            model.act(CallbackAction.EDIT, original, null)
            model.draft(requireNotNull(model.uiState.value.draft).copy(label = "My draft"))
            fixture.coordinator.save(
                CallbackPolicy.edit(original).copy(label = "Other editor"),
                original,
            )
            model.act(CallbackAction.SAVE, null, null)
            runCurrent()
            assertEquals("Other editor", fixture.store.get(original.id)?.label)
            assertEquals("My draft", model.uiState.value.draft?.label)
            assertEquals(R.string.callback_conflict, model.uiState.value.status)
        }
    }

    @Test
    fun leavingOrChangingTheReviewedRowWithdrawsDialAuthority() = runTest {
        val fixture = CallbackTestFixture()
        fixture.coordinator.save(fixture.draft(false), null)
        val original = fixture.store.records.values.single()
        withModel(fixture) { model ->
            model.act(CallbackAction.DIAL, original, null)
            model.pause()
            assertNull(model.takeDialNumber())
            model.act(CallbackAction.DIAL, original, null)
            fixture.coordinator.save(
                CallbackPolicy.edit(original).copy(number = "+1 (202) 555-0101"),
                original,
            )
            runCurrent()
            assertNull(model.takeDialNumber())
            model.act(CallbackAction.DIAL, fixture.store.get(original.id), null)
            assertEquals("+12025550101", model.takeDialNumber())
            assertNull(model.takeDialNumber())
        }
    }

    @Test
    fun pageControlsBoundVisibleRowsWhileRetainingTheFullQueueCount() = runTest {
        val fixture = CallbackTestFixture()
        repeat(CallbackPolicy.PAGE_SIZE + 1) {
            fixture.coordinator.save(fixture.draft(false), null)
        }
        withModel(fixture) { model ->
            runCurrent()
            assertEquals(26, model.uiState.value.count)
            assertEquals(25, model.uiState.value.rows.size)
            assertEquals(2, model.uiState.value.pages)
            val firstIds = model.uiState.value.rows.map { it.id }.toSet()
            model.act(CallbackAction.OLDER, null, null)
            assertEquals(1, model.uiState.value.rows.size)
            assertFalse(model.uiState.value.rows.single().id in firstIds)
            model.act(CallbackAction.SHOW_COMPLETED, null, null)
            assertTrue(model.uiState.value.rows.isEmpty())
            assertEquals(0, model.uiState.value.page)
        }
    }

    @Test
    fun committedSaveWithCleanupFailureClosesTheDraftAndReportsReminderRetry() = runTest {
        val fixture = CallbackTestFixture()
        fixture.notifications.failCancel = true
        withModel(fixture) { model ->
            model.act(CallbackAction.NEW, null, null)
            model.draft(requireNotNull(model.uiState.value.draft).copy(label = "Saved once"))
            model.act(CallbackAction.SAVE, null, null)
            runCurrent()
            assertNull(model.uiState.value.draft)
            assertEquals(1, fixture.store.records.size)
            assertEquals(
                CallbackReminderState.RETRY,
                fixture.store.records.values.single().reminderState,
            )
            assertEquals(R.string.callback_reminder_retry, model.uiState.value.status)
        }
    }

    private suspend fun TestScope.withModel(
        fixture: CallbackTestFixture,
        block: suspend TestScope.(CallbackQueueViewModel) -> Unit,
    ) {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModels = ViewModelStore()
        try {
            val factory = viewModelFactory {
                initializer {
                    CallbackQueueViewModel(
                        fixture.store,
                        fixture.coordinator,
                        fixture.notifications,
                        CallbackContacts { emptyList() },
                    )
                }
            }
            val model = ViewModelProvider.create(viewModels, factory)[CallbackQueueViewModel::class]
            runCurrent()
            block(model)
        } finally {
            viewModels.clear()
            Dispatchers.resetMain()
        }
    }
}

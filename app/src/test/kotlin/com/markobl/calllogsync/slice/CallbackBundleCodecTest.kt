// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.app.Application
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37], application = Application::class)
class CallbackBundleCodecTest {
    @Test
    fun encryptedFileRoundTripsOnlyAuthoredContentAndHasItsOwnEnvelopeType() {
        val plaintext = CallbackBundleCodec.encode(listOf(record), record.updatedAt)
        val passphrase = "four synthetic archive words".toCharArray()
        try {
            val encrypted =
                EncryptedAnnotationBackup.encrypt(
                    plaintext,
                    passphrase,
                    PortableBackupKind.CALLBACKS,
                )
            assertThrows(IllegalArgumentException::class.java) {
                EncryptedAnnotationBackup.parse(encrypted)
            }
            val opened =
                EncryptedAnnotationBackup.parse(encrypted, PortableBackupKind.CALLBACKS)
                    .decrypt(passphrase)
            val decoded = CallbackBundleCodec.decode(opened).single()
            assertEquals(record, decoded)
            assertEquals(CallbackReminderState.OFF, decoded.restored().reminderState)
            assertFalse(decoded.restored().reminderEnabled)
            assertFalse(decoded.restored().needsReminder())
            assertNull(decoded.restored().annotationId)
            opened.fill(0)
        } finally {
            passphrase.fill('\u0000')
            plaintext.fill(0)
        }
    }

    @Test
    fun rejectsAuthorityFieldsTamperedTypesAndDuplicateIdentities() {
        for ((field, value) in
            listOf(
                "reminderEnabled" to true,
                "annotationId" to record.id,
                "generation" to 10,
                "revision" to "2",
                "completed_at_ms" to record.createdAt - 1,
            )) {
            val document =
                JSONObject(
                    CallbackBundleCodec.encode(listOf(record), record.updatedAt).decodeToString(),
                )
            document.getJSONArray("callbacks").getJSONObject(0).put(field, value)
            assertThrows(IllegalArgumentException::class.java) {
                CallbackBundleCodec.decode(document.toString().toByteArray())
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            CallbackBundleCodec.encode(listOf(record, record), record.updatedAt)
        }
        assertThrows(IllegalArgumentException::class.java) {
            CallbackBundleCodec.decode(ByteArray(CallbackBundleCodec.MAX_BYTES + 1))
        }
    }

    private val record =
        PortableCallback(
            "a124eb30-ab1f-4bda-903f-925a63393462",
            2,
            100,
            200,
            "Fixture café",
            "5550100",
            300,
            "Australia/Brisbane",
            150,
        )
}

// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.app.Activity
import android.content.ContentProviderOperation
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import android.provider.ContactsContract.Data
import android.provider.ContactsContract.RawContacts
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.markobl.calllogsync.R
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AndroidContactPickerTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun systemPickerGrantsOnlyTheSelectedNumberFromAMultipleNumberContact() {
        check(Build.HARDWARE == "ranchu")
        val context = compose.activity.applicationContext
        val ui = RenderedUi(InstrumentationRegistry.getInstrumentation())
        val label = "Synthetic Contact ${UUID.randomUUID().toString().take(8)}"
        val fixture = ContactFixture(context)
        val contact = fixture.insert(label)
        try {
            assertEquals(
                PackageManager.PERMISSION_DENIED,
                context.checkSelfPermission(Manifest.permission.READ_CONTACTS),
            )
            val selected = AtomicReference<Uri?>()
            showPicker(selected::set)
            compose.onNodeWithTag("contact_picker_test").performClick()
            ui.await({ ui.find(label, false) != null }, "Synthetic contact did not appear")
            selectPickerControl(ui, label)
            selectPickerControl(ui, SECOND_NUMBER)
            selectPickerControl(ui, "Done")
            compose.waitUntil(timeoutMillis = 10_000) { selected.get() != null }
            verifySession(context, checkNotNull(selected.get()))
            assertEquals(
                PackageManager.PERMISSION_DENIED,
                context.checkSelfPermission(Manifest.permission.READ_CONTACTS),
            )
        } finally {
            fixture.remove(contact)
        }
    }

    private fun selectPickerControl(ui: RenderedUi, label: String) {
        ui.await({ ui.find(label, false)?.packageName == PICKER_PACKAGE }, "Picker control missing")
        val control =
            generateSequence(ui.find(label, false)) { it.parent }
                .takeWhile { it.packageName == PICKER_PACKAGE }
                .firstOrNull { it.isVisibleToUser && it.isClickable }
        assertTrue(
            "System picker control could not be selected",
            control?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true,
        )
    }

    private fun showPicker(onResult: (Uri?) -> Unit) {
        compose.enableAccessibilityChecks()
        compose.setContent {
            val picker =
                rememberLauncherForActivityResult(
                    ActivityResultContracts.StartActivityForResult(),
                ) {
                    onResult(it.data?.data?.takeIf { _ -> it.resultCode == Activity.RESULT_OK })
                }
            CallTrackTheme {
                CallTrackScaffold(R.string.callback_title, null) {
                    ActionButton(
                        "Pick contact",
                        "contact_picker_test",
                        true,
                        {
                            picker.launch(callbackContactPickerIntent())
                        },
                    )
                }
            }
        }
    }

    private fun verifySession(context: Context, uri: Uri) = runBlocking {
        val numbers = runCatching {
            CallbackContactSource(context).numbers(uri)
        }
            .getOrElse { error ->
                val columns = runCatching {
                    context.contentResolver.query(uri, null, null, null, null).use {
                        it?.columnNames?.toList()
                    }
                }
                    .getOrNull()
                throw AssertionError(
                    "${error.javaClass.simpleName} for ${uri.scheme} authority ${uri.host}, columns $columns",
                )
            }
        assertEquals(
            "Only the explicitly selected number should be accessible",
            listOf(SECOND_NUMBER),
            numbers,
        )
    }

    private class ContactFixture(private val context: Context) {
        fun insert(label: String): Uri = asShell {
            val ops =
                arrayListOf(
                    ContentProviderOperation.newInsert(RawContacts.CONTENT_URI)
                        .withValue(
                            RawContacts.AGGREGATION_MODE,
                            RawContacts.AGGREGATION_MODE_DISABLED,
                        )
                        .build(),
                    data(StructuredName.CONTENT_ITEM_TYPE, label),
                    data(Phone.CONTENT_ITEM_TYPE, FIRST_NUMBER, Phone.TYPE_MOBILE),
                    data(Phone.CONTENT_ITEM_TYPE, SECOND_NUMBER, Phone.TYPE_WORK),
                )
            checkNotNull(
                context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops).first().uri,
            )
        }

        fun remove(contact: Uri) = asShell {
            assertTrue(context.contentResolver.delete(contact, null, null) > 0)
        }

        private fun data(type: String, value: String, kind: Int? = null): ContentProviderOperation =
            ContentProviderOperation.newInsert(Data.CONTENT_URI)
                .withValueBackReference(Data.RAW_CONTACT_ID, 0)
                .withValue(Data.MIMETYPE, type)
                .withValue(Data.DATA1, value)
                .apply { kind?.let { withValue(Data.DATA2, it) } }
                .build()

        private fun <T> asShell(action: () -> T): T {
            val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
            automation.adoptShellPermissionIdentity(
                Manifest.permission.READ_CONTACTS,
                Manifest.permission.WRITE_CONTACTS,
            )
            return try {
                action()
            } finally {
                automation.dropShellPermissionIdentity()
            }
        }
    }

    private companion object {
        const val FIRST_NUMBER = "5550100"
        const val SECOND_NUMBER = "5550101"
        const val PICKER_PACKAGE = "com.android.contactspicker"
    }
}

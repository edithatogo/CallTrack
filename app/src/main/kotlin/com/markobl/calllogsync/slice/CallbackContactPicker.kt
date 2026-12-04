// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.Data
import android.provider.ContactsPickerSessionContract
import androidx.compose.runtime.Immutable
import java.util.Collections
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun callbackContactPickerIntent(): Intent =
    Intent(ContactsPickerSessionContract.ACTION_PICK_CONTACTS)
        .putExtra(Intent.EXTRA_USE_SYSTEM_CONTACTS_PICKER, true)
        .putStringArrayListExtra(
            ContactsPickerSessionContract.EXTRA_PICK_CONTACTS_REQUESTED_DATA_FIELDS,
            arrayListOf(Phone.CONTENT_ITEM_TYPE),
        )

@Immutable
internal class CallbackPhoneChoices(numbers: List<String>) {
    val numbers: List<String> = Collections.unmodifiableList(ArrayList(numbers))

    override fun toString(): String = "CallbackPhoneChoices(count=${numbers.size})"
}

internal fun interface CallbackContacts {
    suspend fun numbers(uri: Uri): List<String>
}

internal class CallbackContactSource(context: Context) : CallbackContacts {
    private val resolver = context.contentResolver

    override suspend fun numbers(uri: Uri): List<String> =
        withContext(Dispatchers.IO) {
            require(
                uri.scheme == ContentResolver.SCHEME_CONTENT &&
                    uri.host == ContactsPickerSessionContract.AUTHORITY,
            ) {
                "Invalid Android contact picker session"
            }
            val fields = arrayOf(Data.MIMETYPE, Phone.NUMBER)
            checkNotNull(resolver.query(uri, fields, null, null, null)).use { cursor ->
                check(cursor.count <= MAX_PHONE_ROWS) {
                    "Contact selection exceeds the review limit"
                }
                val mime = cursor.getColumnIndexOrThrow(Data.MIMETYPE)
                val number = cursor.getColumnIndexOrThrow(Phone.NUMBER)
                buildSet {
                    while (cursor.moveToNext()) {
                        if (cursor.getString(mime) == Phone.CONTENT_ITEM_TYPE) {
                            val phone = cursor.getString(number) ?: continue
                            runCatching { CallbackPolicy.dialable(phone) }.getOrNull()?.let(::add)
                        }
                    }
                }
                    .toList()
            }
        }

    private companion object {
        const val MAX_PHONE_ROWS = 32
    }
}

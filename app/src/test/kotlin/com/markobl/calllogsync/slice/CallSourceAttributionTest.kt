// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.app.Application
import android.database.MatrixCursor
import android.provider.CallLog.Calls
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37], application = Application::class)
class CallSourceAttributionTest {
    private val phoneOnly = ScanDelivery.Policy(0, true, true, true)
    private val app = "org.calltrack.example_app.calls"
    private val appOnly = ScanDelivery.Policy(0, true, true, true, setOf(app))

    @Test
    fun integratedRowCannotUseThePhoneSourceSentinel() {
        val call = row("phone/.Calls")

        assertNull(call.source)
        assertFalse(phoneOnly.includes(call))
        assertFalse(appOnly.includes(call))
    }

    @Test
    fun missingAndMalformedAppAttributionRemainUnroutable() {
        for (component in
            listOf(
                null,
                "",
                "unflattenable",
                "/.Calls",
                "org..calls/.Calls",
                "org.bad-name/.Calls",
            )) {
            val call = row(component)

            assertNull(component, call.source)
            assertFalse(component, phoneOnly.includes(call))
            assertFalse(component, appOnly.includes(call))
        }
    }

    @Test
    fun validAppAttributionPreservesTheExactPackageAndAccount() {
        for (component in listOf("$app/.Calls", "$app/$app.Calls")) {
            val call = row(component)

            assertEquals(app, call.source)
            assertEquals("synthetic-account", call.phoneAccountId)
            assertEquals(61L, call.seconds)
            assertTrue(appOnly.includes(call))
            assertFalse(phoneOnly.includes(call))
        }
        assertFalse(appOnly.includes(row("org.calltrack.exampleXapp.calls/.Calls")))
    }

    @Test
    fun carrierRowRemainsPhoneEvenWithAnAccountComponent() {
        val call = row("org.calltrack.carrier/.Calls", uuid = null)

        assertEquals(CallRecord.PHONE, call.source)
        assertTrue(phoneOnly.includes(call))
        assertFalse(appOnly.includes(call))
    }

    @Test
    fun legacyCarrierProjectionRetainsItsSource() {
        val call = row(null, appColumns = false)

        assertEquals(CallRecord.PHONE, call.source)
        assertTrue(phoneOnly.includes(call))
        assertFalse(appOnly.includes(call))
    }

    private fun row(
        component: String?,
        uuid: String? = "00000000-0000-4000-8000-000000000023",
        appColumns: Boolean = true,
    ): CallRecord {
        val columns =
            AndroidCallLogSource.PROJECTION +
                if (appColumns) {
                    arrayOf(Calls.UUID, Calls.PHONE_ACCOUNT_COMPONENT_NAME)
                } else {
                    emptyArray()
                }
        return MatrixCursor(columns).use { cursor ->
            val values = cursor.newRow()
            values.add(Calls._ID, 1L)
            values.add(Calls.NUMBER, "5550100")
            values.add(Calls.TYPE, Calls.OUTGOING_TYPE)
            values.add(Calls.DATE, 1_000L)
            values.add(Calls.DURATION, 61L)
            values.add(Calls.CACHED_NAME, null)
            values.add(Calls.NUMBER_PRESENTATION, Calls.PRESENTATION_ALLOWED)
            values.add(Calls.PHONE_ACCOUNT_ID, "synthetic-account")
            if (appColumns) {
                values.add(Calls.UUID, uuid)
                values.add(Calls.PHONE_ACCOUNT_COMPONENT_NAME, component)
            }
            checkNotNull(AndroidCallLogSource.first(cursor, "synthetic-namespace"))
        }
    }
}

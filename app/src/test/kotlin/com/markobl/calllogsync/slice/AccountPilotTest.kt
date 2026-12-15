// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountPilotTest {
    @Test
    fun journalDistinguishesReviewFromExclusionAndMissingAccount() {
        val settings =
            ActivationControl.Settings(
                1,
                true,
                mapOf(5L to setOf(app.group), 7L to setOf(app.token)),
                "UTC",
                0,
                true,
                true,
                true,
                reviewSources = mapOf(5L to setOf(app.group)),
            )
        val review = JournalDeliveryReview(emptyList())
        val routes = checkNotNull(currentJournalRouteCoverage(settings, row(2, app), review)).routes
        assertEquals(listOf("REVIEW_REQUIRED", "HELD"), routes.map { it.match.name })
    }

    private fun sim(id: String, sub: Int) =
        CallSourceIdentity("0", "tel.co/tel.co.Sim", id, CallRecord.PHONE, sub)

    private val a = sim("a", 4)
    private val b = sim("b", 5)
    private val app = CallSourceIdentity("0", "chat.one/chat.one.Calls", "a", "chat.one", null)
    private val other = app.copy(component = "chat.two/chat.two.Calls", group = "chat.two")

    private fun row(id: Int, account: CallSourceIdentity, time: Long = 10) =
        CallRecord(
            "test",
            id.toString(),
            time,
            15L,
            1,
            null,
            null,
            1,
            account.opaqueId,
            account.group,
            account.component,
        )

    @Test
    fun scopeAndReplacementNeverFallBackToLabels() {
        val accounts = listOf(a, b, app, app.copy(opaqueId = "b"), other)
        val catalog = AccountDirectory("0", accounts)
        assertEquals(5, accounts.map { it.token }.distinct().size)
        assertEquals(a.token, catalog.match(row(1, a)))
        assertEquals(app.token, catalog.match(row(2, app)))
        assertNull(AccountDirectory("1", accounts).match(row(1, a)))
        assertNull(AccountDirectory("0", listOf(a, a.copy(subscription = 6))).match(row(1, a)))
        assertNull(AccountDirectory("0", emptyList()).match(row(1, a)))
        assertNotEquals(a.token, a.copy(subscription = 7).token)
        assertNotEquals(a.token, a.copy(profile = "1").token)
        assertFalse(a.token.contains("tel.co"))
    }

    @Test
    fun overlappingApprovalAndUnrelatedAccounts() {
        val policy =
            ScanDelivery.Policy(
                0,
                true,
                true,
                true,
                setOf(a.token, app.token, "chat.one"),
                reviewSources = setOf(app.token),
            )
        val directory = AccountDirectory("0", listOf(a, b, app))
        assertEquals(DeliveryMode.REVIEW_REQUIRED, policy.mode(row(1, app), directory))
        assertEquals(DeliveryMode.AUTOMATIC, policy.mode(row(2, a), directory))
        assertNull(policy.mode(row(1, b), directory))
        val replacement = AccountDirectory("0", listOf(sim("a", 6), app))
        assertEquals(DeliveryMode.HELD, policy.mode(row(1, a), replacement))
        assertEquals(DeliveryMode.REVIEW_REQUIRED, policy.mode(row(1, app), replacement))
    }

    @Test
    fun manualPreviewOrdersEligibleRowsAndBindsTheSelection() {
        val directory = AccountDirectory("0", listOf(a, b, app))
        val rows = listOf(row(9, b, 15), row(11, app), row(10, a), row(10, a))
        val selection = setOf(a.token, app.token, app.group)
        val policy = ScanDelivery.Policy(0, true, true, true, selection)
        val result = reviewRows(rows, policy, directory)
        assertEquals(listOf("11", "10"), result.map { it.id })
        assertTrue(
            reviewRows(rows, ScanDelivery.Policy(0, true, true, true, emptySet()), directory)
                .isEmpty(),
        )
        assertNotEquals(reviewFingerprint(row(1, a)), reviewFingerprint(row(1, b)))
    }

    @Test
    fun identicalLabelsAndRevokedAccessCannotBroadenAccountSelections() {
        val accounts = listOf(a, b, app, app.copy(opaqueId = "b"), other)
        val sameLabel = accounts.associate { it.token to "Calls" }
        val directory = AccountDirectory("0", accounts.reversed(), sameLabel)
        val scoped =
            ScanDelivery.Policy(0, true, true, true, setOf(a.token, app.token, other.group))
        assertEquals(DeliveryMode.AUTOMATIC, scoped.mode(row(1, a), directory))
        assertNull(scoped.mode(row(2, b), directory))
        assertNull(scoped.mode(row(3, app.copy(opaqueId = "b")), directory))
        assertEquals(DeliveryMode.HELD, scoped.mode(row(4, a), AccountDirectory.EMPTY))
        assertEquals(DeliveryMode.HELD, scoped.mode(row(5, app), AccountDirectory.EMPTY))
        assertEquals(DeliveryMode.AUTOMATIC, scoped.mode(row(6, other), AccountDirectory.EMPTY))
        val missing = row(7, a.copy(opaqueId = ""))
        assertEquals(DeliveryMode.HELD, scoped.mode(missing, directory))
    }

    @Test
    fun aReceiptNeedsLocalReadbackBeforeItCountsAsVerified() {
        assertEquals(DeliveryEvidence.INSERTED, DurableDelivery.State.ATTEMPTED.evidence())
        assertEquals(DeliveryEvidence.UNRESOLVED, DurableDelivery.State.IN_FLIGHT.evidence())
        assertEquals(DeliveryEvidence.LOCAL_READBACK, DurableDelivery.State.CONFIRMED.evidence())
    }
}

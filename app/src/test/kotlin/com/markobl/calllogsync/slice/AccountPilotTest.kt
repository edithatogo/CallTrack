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
    fun accountControlsDifferFromTheGroupEvenWhenAndroidUsesTheSameName() {
        val group = AccountOption(CallRecord.PHONE, "Phone calls", setOf(SourceCoverage.DISCOVERED))
        val phone = AccountOption(a.token, group.name, setOf(SourceCoverage.REGISTERED))
        val chat = AccountOption(app.group, "Chat", setOf(SourceCoverage.OBSERVED))
        val individual = AccountOption(app.token, chat.name, setOf(SourceCoverage.REGISTERED))
        val second = phone.copy(token = b.token)
        fun labels(options: List<AccountOption>) =
            labelAccounts(options) { name, n -> "$name · Account $n" }.associateBy { it.token }

        val single = labels(listOf(group, phone, chat, individual))
        assertEquals(group, single[group.token])
        assertEquals(chat, single[chat.token])
        assertEquals("Phone calls · Account 1", single[phone.token]?.name)
        assertEquals("Chat · Account 1", single[individual.token]?.name)
        assertEquals(phone, labels(listOf(phone))[phone.token])
        val both = listOf(group, phone, second)
        assertEquals(3, labels(both).values.map { it.name }.distinct().size)
        assertEquals(labels(both), labels(both.reversed()))
    }

    @Test
    fun aReturningAccountStaysHeldWhileAnotherRouteSharesItsCalendar() {
        val settings =
            ActivationControl.Settings(
                1,
                true,
                mapOf(5L to setOf(a.token, app.group), 7L to setOf(b.token)),
                "UTC",
                0,
                true,
                true,
                true,
                mapOf(5L to "a".repeat(64), 7L to "b".repeat(64)),
                reviewSources = mapOf(5L to setOf(a.token)),
            )
        val swapped = mapOf(5L to "a".repeat(64), 7L to "c".repeat(64))
        val held = settings.withUnavailableRoutes(swapped, setOf(a.token))
        val directory = AccountDirectory("0", listOf(a, b, app))
        assertFalse(held.same(settings))
        assertTrue(held.same(held.withUnavailableRoutes(settings.calendarBindings, emptySet())))
        assertEquals(settings.calendarBindings, held.calendarBindings)
        assertEquals(settings.reviewSources, held.paused().reviewSources)
        assertEquals(held.heldSources, held.paused().heldSources)
        assertEquals(DeliveryMode.HELD, held.policy(5).mode(row(1, a), directory))
        assertEquals(DeliveryMode.AUTOMATIC, held.policy(5).mode(row(2, app), directory))
        assertEquals(DeliveryMode.HELD, held.policy(7).mode(row(3, b), directory))
    }

    @Test
    fun illustrativePreviewExcludesHeldAccountsEvenIfTheirHandlesReturn() {
        val history = JournalSnapshot(listOf(row(1, a), row(2, app)), 1234, "UTC", false)
        val preview =
            RoutingPreview.evaluate(
                history,
                mapOf(5L to setOf(a.token, app.group), 6L to setOf(a.token)),
                emptyMap(),
                true,
                true,
                true,
                AccountDirectory("0", listOf(a, app)),
                held = mapOf(5L to setOf(a.token), 6L to setOf(a.token)),
            )
        assertEquals(
            listOf(RoutingPreview.Destination(5, 1, 1), RoutingPreview.Destination(6, 0, 0)),
            preview.destinations,
        )
    }

    @Test
    fun routeChangesAreIndependentAndNeverRebindAReusedCalendarId() {
        val original = "a".repeat(64)
        val replacement = "b".repeat(64)
        val initial = RouteDraft()
        val first = initial.edit(5L, original, a.token, RouteChoice.REVIEW)
        val shared = first.edit(5L, original, app.group, RouteChoice.AUTOMATIC)
        val both = shared.edit(6L, replacement, a.token, RouteChoice.AUTOMATIC)
        assertTrue(initial.destinations.isEmpty())
        assertEquals(mapOf(5L to setOf(a.token)), both.reviews)
        assertEquals(setOf(a.token, app.group), both.destinations[5])
        assertEquals(setOf(a.token), both.destinations[6])
        val held = both.reconcile(mapOf(5L to replacement, 6L to replacement), emptySet())
        assertEquals(original, held.bindings[5])
        assertEquals(setOf(a.token, app.group), held.held[5])
        assertEquals(held, held.edit(5L, replacement, app.group, RouteChoice.AUTOMATIC))
        val removed = held.edit(5L, null, a.token, RouteChoice.OFF)
        assertTrue(removed.reviews.isEmpty())
        assertEquals(setOf(app.group), removed.held[5])
        val cleared = removed.edit(5L, null, app.group, RouteChoice.OFF)
        assertFalse(5L in cleared.bindings)
        assertEquals(setOf(6L), cleared.destinations.keys)
        assertTrue(cleared.held.isEmpty())
    }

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
    fun latestSelectionCanStartAfterTheFirstPageAndOverlappingGroupsStayUnique() {
        val directory = AccountDirectory("0", listOf(a, b, app))
        val size = PagedCalls.MAX_PAGE_SIZE
        val newer = (1..size).map { row(it, b, (size + 1L) - it) }
        val matches = listOf(row(size + 2, app, 0), row(size + 1, a, 0))
        val history =
            CallJournal.read(
                page = { before, limit ->
                    if (before == null) newer.take(limit) else matches.take(limit)
                },
                capturedAt = 1_000,
                timezone = "UTC",
            )
        val choice = setOf(a.token, app.token, app.group)
        val selected =
            reviewRows(history.calls, ScanDelivery.Policy(0, true, true, true, choice), directory)
        assertEquals(matches, selected)
        assertFalse(history.truncated)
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

// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteRulesTest {
    @Test
    fun exclusionMatchingIsExactAndAmbiguousNumbersFailClosed() {
        val rules = RouteRules(excludedNumbers = setOf("+61 (400) 123-456"))
        assertEquals(setOf("+61400123456"), rules.excludedNumbers)
        assertFalse(rules.includes(call(number = "+61 400 123 456"), "UTC"))
        assertTrue(rules.includes(call(number = "0400123456"), "UTC"))
        assertFalse(rules.includes(call(number = null), "UTC"))
        assertFalse(rules.includes(call(number = "call@example.test"), "UTC"))
        assertFalse(rules.includes(call(number = "+61400123457", presentation = 2), "UTC"))
        assertThrows(IllegalArgumentException::class.java) {
            RouteRules(excludedNumbers = setOf("++123"))
        }
        assertThrows(IllegalArgumentException::class.java) {
            RouteRules(excludedNumbers = setOf("１２３"))
        }
    }

    @Test
    fun minimumAndHiddenFiltersCombineWithoutReclassifyingCallDirection() {
        val rules = RouteRules(minimumSeconds = 30, excludeHidden = true)
        assertFalse(rules.includes(call(seconds = 29), "UTC"))
        assertTrue(rules.includes(call(seconds = 30), "UTC"))
        assertFalse(rules.includes(call(seconds = 30, presentation = 3), "UTC"))
        val policy = ScanDelivery.Policy(0, false, true, false, rules = rules)
        assertFalse(policy.includes(call(seconds = 40)))
        assertTrue(policy.includes(call(seconds = 40, type = 2)))
        assertFalse(policy.includes(call(seconds = 40, type = 6)))
        assertThrows(IllegalArgumentException::class.java) { RouteRules(minimumSeconds = -1) }
        assertThrows(IllegalArgumentException::class.java) { RouteRules(minimumSeconds = 86_401) }
    }

    @Test
    fun workHoursUseSavedZoneAndHalfOpenBoundaries() {
        val work = RouteRules(schedule = RouteSchedule.WORK_HOURS)
        assertFalse(work.includes(call(at = "2026-11-29T22:59:59Z"), "Australia/Brisbane"))
        assertTrue(work.includes(call(at = "2026-11-29T23:00:00Z"), "Australia/Brisbane"))
        assertTrue(work.includes(call(at = "2026-11-30T06:59:59Z"), "Australia/Brisbane"))
        assertFalse(work.includes(call(at = "2026-11-30T07:00:00Z"), "Australia/Brisbane"))
        assertFalse(work.includes(call(at = "2026-11-28T00:00:00Z"), "Australia/Brisbane"))
        assertTrue(work.includes(call(at = "2026-03-09T13:00:00Z"), "America/New_York"))
        assertFalse(work.includes(call(at = "2026-03-06T13:00:00Z"), "America/New_York"))
        assertThrows(java.time.DateTimeException::class.java) {
            work.includes(call(), "invalid-zone")
        }
    }

    @Test
    fun weekendProfilesAreComplementaryInTheCapturedZone() {
        val instant = call(at = "2026-11-29T23:30:00Z")
        val weekend = RouteRules(schedule = RouteSchedule.WEEKENDS)
        val weekday = RouteRules(schedule = RouteSchedule.WEEKDAYS)
        assertTrue(weekend.includes(instant, "UTC"))
        assertFalse(weekday.includes(instant, "UTC"))
        assertFalse(weekend.includes(instant, "Australia/Brisbane"))
        assertTrue(weekday.includes(instant, "Australia/Brisbane"))
    }

    @Test
    fun callerDetailControlsNeverFallBackToNumbersAndKeepLegacyMappingExact() {
        val source = call()
        val full = CallEvent.from(source, "UTC")
        assertEquals("Incoming: Synthetic caller", full.title)
        assertEquals("Number: +61400123456\nActual duration: 60 seconds", full.description)
        assertEquals(
            full.fingerprint(),
            CallEvent.from(source, "UTC", CallerDetails.FULL).fingerprint(),
        )
        val name = CallEvent.from(source, "UTC", CallerDetails.NAME_ONLY)
        assertEquals(full.title, name.title)
        assertFalse(name.description!!.contains("+61400123456"))
        val hidden = CallEvent.from(source, "UTC", CallerDetails.NONE)
        assertFalse(hidden.title!!.contains("Synthetic caller"))
        assertFalse(hidden.description!!.contains("+61400123456"))
        assertEquals(full.start, hidden.start)
        assertEquals(full.end, hidden.end)
        assertEquals(full.marker, hidden.marker)
        assertNotEquals(full.fingerprint(), hidden.fingerprint())
        assertFalse(
            CallEvent.from(call(name = null), "UTC", CallerDetails.NAME_ONLY)
                .title!!
                .contains("+61400123456"),
        )
        for (details in CallerDetails.entries) {
            val restricted = CallEvent.from(call(presentation = 2), "UTC", details)
            assertFalse(restricted.title!!.contains("Synthetic caller"))
            assertFalse(restricted.description!!.contains("+61400123456"))
        }
    }

    @Test
    fun previewPreservesOverlappingDestinationsAndSourceTypeBoundaries() {
        val app = "org.calltrack.fixture"
        val snapshot =
            JournalSnapshot(
                listOf(
                    call(),
                    call(id = "2", seconds = 10),
                    call(id = "3", source = app),
                    call(id = "4", type = 6),
                ),
                1234,
                "UTC",
                true,
            )
        val preview =
            RoutingPreview.evaluate(
                snapshot,
                mapOf(7L to setOf(CallRecord.PHONE), 8L to setOf(CallRecord.PHONE, app)),
                mapOf(
                    7L to RouteRules(minimumSeconds = 30),
                    8L to RouteRules(callerDetails = CallerDetails.NONE),
                ),
                true,
                false,
                false,
            )
        assertEquals(4, preview.loaded)
        assertEquals(1234L, preview.capturedAt)
        assertTrue(preview.truncated)
        assertEquals(
            listOf(RoutingPreview.Destination(7, 2, 1), RoutingPreview.Destination(8, 3, 3)),
            preview.destinations,
        )
        assertFalse(preview.toString().contains("Synthetic caller"))
        assertFalse(preview.toString().contains("+61400123456"))
    }

    @Test
    fun rulesAreImmutableBoundedAndCannotAttachToAnUnselectedDestination() {
        val original = mutableSetOf("123")
        val rule = RouteRules(excludedNumbers = original)
        original.add("456")
        assertEquals(setOf("123"), rule.excludedNumbers)
        assertThrows(UnsupportedOperationException::class.java) {
            (rule.excludedNumbers as MutableSet<String>).add("456")
        }
        assertThrows(IllegalArgumentException::class.java) {
            RouteRules(excludedNumbers = (1..51).map(Int::toString).toSet())
        }
        assertThrows(IllegalArgumentException::class.java) {
            RouteRuleDraft(minimumSeconds = "wrong").parse()
        }
        assertThrows(IllegalArgumentException::class.java) {
            RouteRuleDraft(excludedNumbers = "1".repeat(4097)).parse()
        }
        assertThrows(IllegalArgumentException::class.java) { settings(mapOf(8L to rule)) }
        assertEquals(rule, RouteRuleDraft.from(rule).parse())
    }

    @Test
    fun ruleChangesInvalidateWorkersAndPausePreservesTheExactPolicy() {
        val store =
            object : ActivationControl.Store {
                var value: ActivationControl.Settings? = null

                override fun get() = value

                override fun put(settings: ActivationControl.Settings?) {
                    value = settings
                }
            }
        val control = ActivationControl(store)
        val old = control.activate(7, "UTC", 100, true, true, true)
        val rules = mapOf(7L to RouteRules(callerDetails = CallerDetails.NONE))
        val changed =
            control.activate(
                mapOf(7L to setOf(CallRecord.PHONE)),
                "UTC",
                200,
                true,
                true,
                true,
                routingRules = rules,
            )
        assertEquals(2L, changed.generation)
        assertFalse(control.allowed(old))
        assertTrue(control.allowed(changed))
        assertFalse(changed.same(settings(emptyMap(), changed.generation, changed.start)))
        control.pause()
        assertFalse(control.allowed(changed))
        assertEquals(rules, control.current()!!.routingRules)
        assertFalse(control.current()!!.enabled)
    }

    private fun settings(rules: Map<Long, RouteRules>, generation: Long = 1, start: Long = 0) =
        ActivationControl.Settings(
            generation,
            true,
            mapOf(7L to setOf(CallRecord.PHONE)),
            "UTC",
            start,
            true,
            true,
            true,
            rules = rules,
        )

    private fun call(
        id: String = "1",
        at: String = "2026-11-30T10:00:00Z",
        seconds: Long = 60,
        type: Int = 1,
        name: String? = "Synthetic caller",
        number: String? = "+61400123456",
        presentation: Int? = 1,
        source: String? = CallRecord.PHONE,
    ) =
        CallRecord(
            "rules-fixture",
            id,
            Instant.parse(at).toEpochMilli(),
            seconds,
            type,
            name,
            number,
            presentation,
            null,
            source,
        )
}

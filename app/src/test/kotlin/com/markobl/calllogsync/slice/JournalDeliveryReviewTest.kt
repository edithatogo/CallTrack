// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalDeliveryReviewTest {
    @Test
    fun modernRecordsMatchEachKnownSourceWithoutChangingTheirRecordedStates() {
        for (source in listOf(CallRecord.PHONE, "org.calltrack.fixture")) {
            val selected = call(source = source)
            val records =
                DurableDelivery.State.entries
                    .filter { it != DurableDelivery.State.LEGACY }
                    .mapIndexed { index, state -> receipt(selected, index.toLong(), state) }
            val review = matchJournalDeliveries(selected, selected, records)
            assertEquals(records, review.records)
            assertEquals(0, review.excluded)
            assertFalse(review.truncated)
            assertNull(review.problem)
        }
    }

    @Test
    fun equalFactsFromAnotherRowNamespaceOrSourceDoNotIdentifyTheSelectedCall() {
        val selected = call()
        val unrelated =
            listOf(
                call(id = "8"),
                call(namespace = "another-fixture"),
                call(source = "org.calltrack.fixture"),
            )
        unrelated.forEach { other ->
            val review = matchJournalDeliveries(selected, selected, listOf(receipt(other)))
            assertTrue(review.records.isEmpty())
            assertEquals(1, review.excluded)
            assertNull(review.problem)
        }
    }

    @Test
    fun cachedNameChangesDoNotInvalidateSourceIdentity() {
        val selected = call(name = "Fixture old label")
        val record = receipt(selected)
        val current = call(name = "Fixture updated label")
        assertEquals(
            JournalDeliveryReview(listOf(record)),
            matchJournalDeliveries(selected, current, listOf(record)),
        )
    }

    @Test
    fun restrictedCallerPresentationCanStillHaveVerifiedLocalSourceEvidence() {
        val selected = call(presentation = 2)
        val record = receipt(selected)
        assertFalse(selected.identityAllowed)
        assertEquals(
            JournalDeliveryReview(listOf(record)),
            matchJournalDeliveries(selected, selected, listOf(record)),
        )
        assertFalse(record.toString().contains(selected.key()))
        assertFalse(record.toString().contains(CallIdentity.signature(selected)))
        assertFalse(record.toString().contains(requireNotNull(selected.number)))
    }

    @Test
    fun freshProviderIdentityChangesBlockEvenAnOtherwiseMatchingReceipt() {
        val selected = call()
        val records = listOf(receipt(selected))
        val changed =
            listOf(
                call(id = "8"),
                call(namespace = "another-fixture"),
                call(source = "org.calltrack.fixture"),
                call(source = null),
                call(account = "another-fixture-account"),
                call(start = 1_001),
                call(seconds = 21),
                call(type = 2),
                call(number = "001240"),
                call(number = null),
                call(presentation = 2),
                call(presentation = null),
            )
        changed.forEach { current ->
            assertEquals(
                JournalDeliveryReview(emptyList(), problem = JournalDeliveryProblem.SOURCE_CHANGED),
                matchJournalDeliveries(selected, current, records),
            )
        }
    }

    @Test
    fun changedPresentationMetadataBlocksMatchingEvenWhenVisibilityIsUnchanged() {
        val selected = call(presentation = 2)
        val current = call(presentation = 3)
        assertEquals(CallIdentity.signature(selected), CallIdentity.signature(current))
        assertEquals(
            JournalDeliveryProblem.SOURCE_CHANGED,
            matchJournalDeliveries(selected, current, listOf(receipt(selected))).problem,
        )
    }

    @Test
    fun missingFreshSourceNeverExposesMatchingRecords() {
        val selected = call()
        assertEquals(
            JournalDeliveryReview(emptyList(), problem = JournalDeliveryProblem.SOURCE_MISSING),
            matchJournalDeliveries(selected, null, listOf(receipt(selected))),
        )
    }

    @Test
    fun unknownOrInvalidSourceIsReportedBeforeMissingOrChangedFreshRows() {
        for (source in listOf(null, "", "unattributed", "org", "org..fixture")) {
            val selected = call(source = source)
            for (current in listOf(null, call())) {
                assertEquals(
                    JournalDeliveryReview(
                        emptyList(),
                        problem = JournalDeliveryProblem.UNKNOWN_SOURCE,
                    ),
                    matchJournalDeliveries(selected, current, listOf(receipt(selected))),
                )
            }
        }
    }

    @Test
    fun legacyIncompleteAndMismatchedReceiptIdentityIsExcluded() {
        val selected = call()
        val valid = receipt(selected)
        val rejected =
            listOf(
                valid.copy(sourceKey = "unmatched-fixture-key"),
                valid.copy(sourceSignature = null),
                valid.copy(sourceSignature = ""),
                valid.copy(sourceSignature = CallIdentity.signature(call(number = "001240"))),
                valid.copy(facts = null),
                valid.copy(state = DurableDelivery.State.LEGACY),
                valid.copy(calendar = -1),
            )
        rejected.forEach { record ->
            assertEquals(
                JournalDeliveryReview(emptyList(), excluded = 1),
                matchJournalDeliveries(selected, selected, listOf(record)),
            )
        }
    }

    @Test
    fun sourceFactsRequireExactValuesAndPresentationEvidenceDespiteMatchingSignature() {
        val selected = call()
        val record = receipt(selected)
        val mismatchedFacts =
            listOf(
                facts(start = 1_001),
                facts(seconds = 21),
                facts(type = 2),
                facts(presentation = 2),
                facts(presentation = null),
                facts(presentationSupplied = false),
                facts(presentation = null, presentationSupplied = false),
            )
        mismatchedFacts.forEach { facts ->
            assertEquals(
                JournalDeliveryReview(emptyList(), excluded = 1),
                matchJournalDeliveries(selected, selected, listOf(record.copy(facts = facts))),
            )
        }
    }

    @Test
    fun multipleDestinationsRetainOnlyVerifiedRecordsAndCountExcludedEvidenceSeparately() {
        val selected = call()
        val first = receipt(selected, 1, DurableDelivery.State.READY)
        val second = receipt(selected, 3, DurableDelivery.State.SUPPRESSED)
        val records =
            listOf(
                first,
                receipt(selected, 2).copy(sourceSignature = null),
                second,
                receipt(call(id = "8"), 4),
            )
        assertEquals(
            JournalDeliveryReview(listOf(first, second), excluded = 2),
            matchJournalDeliveries(selected, selected, records),
        )
    }

    @Test
    fun absentEvidenceIsDistinctFromAnUnverifiableSourceOrExcludedRecord() {
        val selected = call()
        assertEquals(
            JournalDeliveryReview(emptyList()),
            matchJournalDeliveries(selected, selected, emptyList()),
        )
    }

    @Test
    fun oneLookaheadRecordDisclosesTruncationWithoutIncludingItsFactsOrExclusionCount() {
        val selected = call()
        val visible = (1L..JOURNAL_DELIVERY_LIMIT.toLong()).map { receipt(selected, it) }
        assertEquals(
            JournalDeliveryReview(visible),
            matchJournalDeliveries(selected, selected, visible),
        )
        val lookahead = receipt(selected, JOURNAL_DELIVERY_LIMIT + 1L, DurableDelivery.State.LEGACY)
        assertEquals(
            JournalDeliveryReview(visible, truncated = true),
            matchJournalDeliveries(selected, selected, visible + lookahead),
        )
    }

    @Test
    fun excessiveInputAndDuplicateDestinationsFailClosed() {
        val selected = call()
        val excessive = (0L..JOURNAL_DELIVERY_LIMIT + 1L).map { receipt(selected, it) }
        assertThrows(IllegalArgumentException::class.java) {
            matchJournalDeliveries(selected, selected, excessive)
        }
        val record = receipt(selected)
        assertThrows(IllegalArgumentException::class.java) {
            matchJournalDeliveries(
                selected,
                selected,
                listOf(record, record.copy(state = DurableDelivery.State.REVIEW)),
            )
        }
    }

    @Test
    fun currentRouteCoverageSeparatesRuleMatchesFromHistoricalReceipts() {
        val selected = call()
        val settings =
            ActivationControl.Settings(
                1,
                true,
                mapOf(101L to setOf(CallRecord.PHONE), 202L to setOf("org.calltrack.fixture")),
                "UTC",
                1_000,
                true,
                false,
                false,
            )
        val review =
            matchJournalDeliveries(
                selected,
                selected,
                listOf(
                    receipt(selected, 101),
                    receipt(selected, 303, DurableDelivery.State.REVIEW),
                ),
            )
        val result = requireNotNull(currentJournalRouteCoverage(settings, selected, review))
        assertEquals(
            listOf(
                JournalRouteCoverageRow(
                    1,
                    CurrentRouteMatch.RULE_MATCH,
                    DurableDelivery.State.CONFIRMED,
                ),
                JournalRouteCoverageRow(2, CurrentRouteMatch.RULE_EXCLUDED, null),
            ),
            result.routes,
        )
        assertEquals(1, result.outsideCurrent)
        assertFalse(result.incompleteLocalEvidence)
        assertFalse(result.toString().contains("101"))
        assertFalse(result.toString().contains("202"))
        val paused =
            requireNotNull(currentJournalRouteCoverage(settings.paused(), selected, review))
        assertTrue(paused.routes.all { it.match == CurrentRouteMatch.PAUSED })
        assertEquals(DurableDelivery.State.CONFIRMED, paused.routes.first().localState)
    }

    @Test
    fun currentRouteCoverageIncludesActivationFenceAndRestrictionWithoutInferringAbsence() {
        val selected = call()
        val settings =
            ActivationControl.Settings(
                1,
                true,
                mapOf(101L to setOf(CallRecord.PHONE), 202L to setOf(CallRecord.PHONE)),
                "UTC",
                1_001,
                true,
                true,
                true,
                rules = mapOf(202L to RouteRules(minimumSeconds = 21)),
            )
        val review = JournalDeliveryReview(emptyList(), excluded = 1, truncated = true)
        val result = requireNotNull(currentJournalRouteCoverage(settings, selected, review))
        assertTrue(result.routes.all { it.match == CurrentRouteMatch.RULE_EXCLUDED })
        assertTrue(result.routes.all { it.localState == null })
        assertTrue(result.incompleteLocalEvidence)
        val later = call(start = 1_002)
        val laterCoverage = requireNotNull(currentJournalRouteCoverage(settings, later, review))
        assertEquals(CurrentRouteMatch.RULE_MATCH, laterCoverage.routes[0].match)
        assertEquals(CurrentRouteMatch.RULE_EXCLUDED, laterCoverage.routes[1].match)
        assertNull(currentJournalRouteCoverage(null, selected, review))
        assertNull(
            currentJournalRouteCoverage(
                settings,
                selected,
                review.copy(problem = JournalDeliveryProblem.SOURCE_CHANGED),
            ),
        )
    }

    private fun call(
        id: String = "7",
        namespace: String = "journal-fixture",
        start: Long = 1_000,
        seconds: Long = 20,
        type: Int = 1,
        name: String? = "Fixture call",
        number: String? = "001230",
        presentation: Int? = 1,
        account: String? = "fixture-account",
        source: String? = CallRecord.PHONE,
    ) = CallRecord(namespace, id, start, seconds, type, name, number, presentation, account, source)

    private fun receipt(
        call: CallRecord,
        calendar: Long = 7,
        state: DurableDelivery.State = DurableDelivery.State.CONFIRMED,
    ) =
        JournalDeliveryRecord(
            call.key(),
            calendar,
            state,
            CallIdentity.signature(call),
            DurableDelivery.SourceFacts.from(call),
        )

    private fun facts(
        start: Long = 1_000,
        seconds: Long = 20,
        type: Int = 1,
        presentation: Int? = 1,
        presentationSupplied: Boolean = true,
    ) = DurableDelivery.SourceFacts(start, seconds, type, presentation, presentationSupplied)
}

// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import com.markobl.calllogsync.R
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CallJournalDeliveryStateTest {
    @Test
    fun onlyAnExplicitActionOnTheAppliedSelectedRowReadsDeliveryEvidence() = runTest {
        val data = JournalTestFixture()
        val read = mutableListOf<CallRecord>()
        val deliveries = JournalDeliveryDataSource { call ->
            read.add(call)
            matchedReview(call)
        }
        withJournalModel(data, deliveries = deliveries) { model ->
            loadJournal(model)
            val token = model.uiState.value.results!!.rows.first().annotationToken
            model.reviewDelivery(token)
            model.details.open(token)
            runCurrent()
            assertTrue(read.isEmpty())
            model.reviewDelivery("not-the-selected-token")
            runCurrent()
            assertTrue(read.isEmpty())
            model.reviewDelivery(token)
            assertTrue(model.uiState.value.detail!!.delivery.busy)
            model.reviewDelivery(token)
            runCurrent()
            assertEquals(listOf(journalTestSnapshot.calls.first()), read)
            val review = model.uiState.value.detail!!.delivery
            assertFalse(review.busy)
            assertEquals(listOf(DurableDelivery.State.CONFIRMED), review.states)
            assertEquals(R.string.journal_delivery_matched, review.status)
            assertFalse(model.uiState.value.canExport)
            assertEquals(1, data.reads)
            assertEquals(0, data.attempts)
            model.changeFilters(JournalFilter(text = "First"))
            model.reviewDelivery(token)
            runCurrent()
            assertNull(model.uiState.value.detail)
            assertEquals(1, read.size)
        }
    }

    @Test
    fun lateDeliveryResultCannotRestoreClosedPausedOrReplacedDetail() = runTest {
        for (change in listOf("close", "pause", "filter", "page", "refresh", "replace")) {
            val finish = CompletableDeferred<JournalDeliveryReview>()
            val deliveries = JournalDeliveryDataSource {
                withContext(NonCancellable) { finish.await() }
            }
            withJournalModel(JournalTestFixture(), deliveries = deliveries) { model ->
                loadJournal(model)
                val rows = model.uiState.value.results!!.rows
                model.details.open(rows.first().annotationToken)
                model.reviewDelivery(rows.first().annotationToken)
                runCurrent()
                when (change) {
                    "close" -> model.details.close()
                    "pause" -> model.pause()
                    "filter" -> model.changeFilters(JournalFilter(text = "Second"))
                    "page" -> model.changePage(false)
                    "refresh" -> model.refresh()
                    "replace" -> model.details.open(rows.last().annotationToken)
                }
                finish.complete(matchedReview(journalTestSnapshot.calls.first()))
                runCurrent()
                if (change == "replace") {
                    assertEquals(
                        rows.last().annotationToken,
                        model.uiState.value.detail!!.selected.annotationToken,
                    )
                    assertTrue(model.uiState.value.detail!!.delivery.states.isEmpty())
                    assertEquals(
                        R.string.journal_delivery_ready,
                        model.uiState.value.detail!!.delivery.status,
                    )
                } else {
                    assertNull("Late result after $change", model.uiState.value.detail)
                }
            }
        }
    }

    @Test
    fun permissionLossDuringDeliveryReadClearsHistoryAndSensitiveQuery() = runTest {
        val data = JournalTestFixture()
        val finish = CompletableDeferred<JournalDeliveryReview>()
        val deliveries = JournalDeliveryDataSource { finish.await() }
        withJournalModel(data, deliveries = deliveries) { model ->
            loadJournal(model)
            model.changeFilters(JournalFilter(text = "First"))
            model.applyFilters()
            val token = model.uiState.value.results!!.rows.single().annotationToken
            model.details.open(token)
            model.reviewDelivery(token)
            runCurrent()
            data.access = false
            finish.complete(matchedReview(journalTestSnapshot.calls.first()))
            runCurrent()
            assertFalse(model.uiState.value.access)
            assertNull(model.uiState.value.results)
            assertNull(model.uiState.value.detail)
            assertEquals("", model.uiState.value.filters.text)
            assertEquals(R.string.journal_permission_needed, model.uiState.value.status)
            assertEquals(0, data.attempts)
        }
    }

    @Test
    fun failedRecheckRemovesEarlierMatchedEvidenceAndDoesNotRestoreItOnRecreation() = runTest {
        var checks = 0
        val deliveries = JournalDeliveryDataSource { call ->
            checks++
            if (checks > 1) throw IOException("Synthetic read failure")
            matchedReview(call)
        }
        val data = JournalTestFixture()
        withJournalModel(data, deliveries = deliveries) { model ->
            loadJournal(model)
            val token = model.uiState.value.results!!.rows.first().annotationToken
            model.details.open(token)
            model.reviewDelivery(token)
            runCurrent()
            assertEquals(1, model.uiState.value.detail!!.delivery.states.size)
            model.reviewDelivery(token)
            assertTrue(model.uiState.value.detail!!.delivery.states.isEmpty())
            runCurrent()
            assertEquals(
                R.string.journal_delivery_failed,
                model.uiState.value.detail!!.delivery.status,
            )
            assertTrue(model.uiState.value.detail!!.delivery.states.isEmpty())
        }
        withJournalModel(data, deliveries = deliveries) { model ->
            model.resume()
            assertNull(model.uiState.value.results)
            assertNull(model.uiState.value.detail)
            assertEquals(2, checks)
        }
    }

    @Test
    fun missingChangedUnknownAndUnverifiedEvidenceNeverPresentMatchedStates() = runTest {
        val cases =
            listOf(
                JournalDeliveryReview(
                    emptyList(),
                    problem = JournalDeliveryProblem.UNKNOWN_SOURCE,
                ) to R.string.journal_delivery_unknown,
                JournalDeliveryReview(
                    emptyList(),
                    problem = JournalDeliveryProblem.SOURCE_MISSING,
                ) to R.string.journal_delivery_missing,
                JournalDeliveryReview(
                    emptyList(),
                    problem = JournalDeliveryProblem.SOURCE_CHANGED,
                ) to R.string.journal_delivery_changed,
                JournalDeliveryReview(emptyList(), excluded = 1) to
                    R.string.journal_delivery_unverified,
                JournalDeliveryReview(emptyList()) to R.string.journal_delivery_none,
            )
        for ((result, expected) in cases) {
            withJournalModel(
                JournalTestFixture(),
                deliveries = JournalDeliveryDataSource { result },
            ) { model ->
                loadJournal(model)
                val token = model.uiState.value.results!!.rows.first().annotationToken
                model.details.open(token)
                model.reviewDelivery(token)
                runCurrent()
                assertEquals(expected, model.uiState.value.detail!!.delivery.status)
                assertTrue(model.uiState.value.detail!!.delivery.states.isEmpty())
                assertFalse(model.uiState.value.detail!!.delivery.busy)
            }
        }
    }

    private fun matchedReview(call: CallRecord) =
        JournalDeliveryReview(
            listOf(
                JournalDeliveryRecord(
                    call.key(),
                    7,
                    DurableDelivery.State.CONFIRMED,
                    CallIdentity.signature(call),
                    DurableDelivery.SourceFacts.from(call),
                ),
            ),
        )
}

// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import java.util.Locale
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthoredNoteSummaryControllerTest {
    @Test
    fun disabledByDefaultNeverChecksDownloadsOrRunsInference() = runTest {
        val summarizer = FakeSummarizer()
        val controller = controller(summarizer)
        controller.select(validRecord)
        controller.checkAvailability()
        controller.downloadModel()
        controller.summarize()
        runCurrent()

        assertFalse(controller.uiState.value.enabled)
        assertEquals(0, summarizer.checks)
        assertEquals(0, summarizer.downloads)
        assertEquals(0, summarizer.inferences)
        assertEquals(NoteSummaryFailure.DISABLED, controller.uiState.value.failure)
        assertNull(controller.uiState.value.preview)
    }

    @Test
    fun separatesAvailabilityCheckModelDownloadAndExplicitSummary() = runTest {
        val summarizer =
            FakeSummarizer(
                initialAvailability = SummarizerAvailability.DOWNLOADABLE,
                downloadResult = SummarizerAvailability.AVAILABLE,
            )
        val controller = controller(summarizer)
        controller.setEnabled(true)
        controller.select(validRecord)

        controller.checkAvailability()
        runCurrent()
        assertEquals(1, summarizer.checks)
        assertEquals(0, summarizer.downloads)
        assertEquals(0, summarizer.inferences)
        assertEquals(SummarizerAvailability.DOWNLOADABLE, controller.uiState.value.availability)
        assertTrue(controller.uiState.value.canDownload)
        assertFalse(controller.uiState.value.canSummarize)

        controller.summarize()
        runCurrent()
        assertEquals(0, summarizer.inferences)
        assertEquals(NoteSummaryFailure.DOWNLOAD_REQUIRED, controller.uiState.value.failure)

        controller.downloadModel()
        runCurrent()
        assertEquals(1, summarizer.downloads)
        assertEquals(0, summarizer.inferences)
        assertEquals(SummarizerAvailability.AVAILABLE, controller.uiState.value.availability)

        controller.summarize()
        runCurrent()
        assertEquals(1, summarizer.inferences)
        val preview = checkNotNull(controller.uiState.value.preview)
        assertEquals(validRecord.id, preview.annotationId)
        assertEquals(validRecord.revision, preview.sourceRevision)
        assertEquals("Workshop logistics confirmed for Friday.", preview.summary)
        assertFalse(preview.toString().contains("Friday"))
    }

    @Test
    fun pauseCancelsInFlightInferenceAndClearsTransientPreview() = runTest {
        val started = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<SummarizerOutcome>()
        val summarizer =
            FakeSummarizer(
                initialAvailability = SummarizerAvailability.AVAILABLE,
                summarizeAction = {
                    started.complete(Unit)
                    gate.await()
                },
            )
        val controller = controller(summarizer)
        controller.setEnabled(true)
        controller.select(validRecord)
        controller.checkAvailability()
        runCurrent()

        controller.summarize()
        runCurrent()
        started.await()
        assertTrue(controller.uiState.value.busy)

        controller.pause()
        gate.complete(SummarizerOutcome.Success("Late stale completion"))
        runCurrent()

        assertFalse(controller.uiState.value.busy)
        assertNull(controller.uiState.value.preview)
    }

    @Test
    fun quotaAndUnsupportedLanguageErrorsLeaveOriginalNoteUntouched() = runTest {
        val quotaSummarizer =
            FakeSummarizer(
                initialAvailability = SummarizerAvailability.AVAILABLE,
                summarizeAction = { SummarizerOutcome.Failure(NoteSummaryFailure.QUOTA_EXCEEDED) },
            )
        val quotaController = controller(quotaSummarizer)
        quotaController.setEnabled(true)
        quotaController.select(validRecord)
        quotaController.checkAvailability()
        runCurrent()
        quotaController.summarize()
        runCurrent()
        assertEquals(NoteSummaryFailure.QUOTA_EXCEEDED, quotaController.uiState.value.failure)
        assertNull(quotaController.uiState.value.preview)

        val frenchSummarizer =
            FakeSummarizer(initialAvailability = SummarizerAvailability.AVAILABLE)
        val frenchController = controller(frenchSummarizer, Locale.FRENCH)
        frenchController.setEnabled(true)
        frenchController.select(validRecord)
        frenchController.checkAvailability()
        runCurrent()
        frenchController.summarize()
        runCurrent()
        assertEquals(0, frenchSummarizer.inferences)
        assertEquals(
            NoteSummaryFailure.UNSUPPORTED_LANGUAGE,
            frenchController.uiState.value.failure,
        )
    }

    private fun TestScope.controller(
        summarizer: FakeSummarizer,
        locale: Locale = Locale.ENGLISH,
    ): AuthoredNoteSummaryController =
        AuthoredNoteSummaryController(
            summarizer = summarizer,
            scope = backgroundScope,
            localeProvider = { locale },
        )

    private class FakeSummarizer(
        private val initialAvailability: SummarizerAvailability =
            SummarizerAvailability.UNAVAILABLE,
        private val downloadResult: SummarizerAvailability = SummarizerAvailability.AVAILABLE,
        private val summarizeAction: suspend () -> SummarizerOutcome = {
            SummarizerOutcome.Success("Workshop logistics confirmed for Friday.")
        },
    ) : AuthoredNoteSummarizer {
        var checks = 0
        var downloads = 0
        var inferences = 0

        override suspend fun checkAvailability(): SummarizerAvailability {
            checks++
            return initialAvailability
        }

        override suspend fun downloadModel(): SummarizerAvailability {
            downloads++
            return downloadResult
        }

        override suspend fun summarize(note: String, languageTag: String): SummarizerOutcome {
            inferences++
            return summarizeAction()
        }
    }

    private companion object {
        val validRecord =
            AnnotationRecord(
                id = "00000000-0000-4000-8000-000000000020",
                revision = 4L,
                createdAtMilliseconds = 1_000L,
                updatedAtMilliseconds = 2_000L,
                note = "Discussed delivery schedule for the community workshop on Friday.",
                tags = listOf("Logistics"),
                outcome = AnnotationOutcome.FOLLOW_UP,
            )
    }
}

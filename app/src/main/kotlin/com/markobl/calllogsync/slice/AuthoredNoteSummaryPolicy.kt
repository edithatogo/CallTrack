// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import java.util.Locale

internal enum class SummarizerAvailability {
    UNCHECKED,
    UNAVAILABLE,
    DOWNLOADABLE,
    DOWNLOADING,
    AVAILABLE,
}

internal enum class NoteSummaryFailure {
    DISABLED,
    UNAVAILABLE,
    DOWNLOAD_REQUIRED,
    INVALID_INPUT,
    UNSUPPORTED_LANGUAGE,
    QUOTA_EXCEEDED,
    FAILED,
}

internal sealed interface SummarizerOutcome {
    data class Success(val text: String) : SummarizerOutcome {
        override fun toString(): String = "Success(length=${text.length})"
    }

    data class Failure(val reason: NoteSummaryFailure) : SummarizerOutcome
}

/** Provider boundary for local authored-note inference; keeps production builds provider-free. */
internal interface AuthoredNoteSummarizer {
    suspend fun checkAvailability(): SummarizerAvailability

    suspend fun downloadModel(): SummarizerAvailability

    suspend fun summarize(note: String, languageTag: String): SummarizerOutcome
}

internal data class ValidatedNoteSummaryInput(
    val annotationId: String,
    val sourceRevision: Long,
    val note: String,
    val languageTag: String,
) {
    override fun toString(): String =
        "ValidatedNoteSummaryInput(revision=$sourceRevision, language=$languageTag)"
}

/**
 * Pure input validation for optional local summarization of one explicitly selected authored note.
 * Rejects unsupported text instead of silently truncating or inferring from call audio/history.
 */
internal object AuthoredNoteSummaryPolicy {
    const val MIN_INPUT_CHARS = 24
    const val MAX_INPUT_CHARS = 4_000
    const val MAX_OUTPUT_CHARS = 1_000
    private val supportedLanguages = setOf("en", "de")

    fun validate(record: AnnotationRecord, locale: Locale): ValidatedNoteSummaryInput? {
        val trimmed = record.note.trim()
        if (trimmed.length !in MIN_INPUT_CHARS..MAX_INPUT_CHARS) return null
        if (!isValidText(trimmed)) return null
        val language = normalizeLanguage(locale) ?: return null
        return ValidatedNoteSummaryInput(record.id, record.revision, trimmed, language)
    }

    fun normalizeLanguage(locale: Locale): String? {
        val language = locale.language.lowercase(Locale.ROOT)
        return language.takeIf { it in supportedLanguages }
    }

    fun sanitizeOutput(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.length > MAX_OUTPUT_CHARS) return null
        return trimmed.takeIf(::isValidText)
    }

    private fun isValidText(value: String): Boolean = runCatching {
        PortableText.validate(value)
    }
        .isSuccess
}

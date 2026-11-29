package com.markobl.calllogsync.slice

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.NoSuchAlgorithmException
import java.util.Objects

/** Immutable public event fields. No network, attendees, reminders or sync-only fields. */
class CallEvent(
    @JvmField val title: String?,
    @JvmField val description: String?,
    @JvmField val start: Long,
    @JvmField val end: Long,
    @JvmField val timezone: String?,
    @JvmField val marker: String?,
) {
    fun fingerprint(): String =
        hash(
            field(title) +
                field(description) +
                start +
                ":" +
                end +
                ":" +
                field(timezone) +
                field(marker),
        )

    companion object {
        private const val PAYPHONE_PRESENTATION = 4

        @JvmStatic
        fun from(call: CallRecord?, timezone: String?): CallEvent =
            from(call, timezone, CallerDetails.FULL)

        @JvmStatic
        fun from(call: CallRecord?, timezone: String?, details: CallerDetails): CallEvent {
            val source = call!!
            val person =
                when {
                    details == CallerDetails.FULL || !source.identityAllowed -> displayName(source)
                    details == CallerDetails.NAME_ONLY && present(source.name) -> source.name
                    else -> "Caller details hidden"
                }
            var description =
                "Number: " +
                    when {
                        details != CallerDetails.FULL -> "Hidden by rule"
                        source.identityAllowed && present(source.number) -> source.number
                        else -> "Unavailable"
                    } +
                    "\nActual duration: ${source.seconds} seconds"
            if (source.source != null && source.source != CallRecord.PHONE) {
                description += "\nCalling app: ${source.source}"
            }
            if (source.seconds == 0L) {
                description += "\nOne-minute visual marker; actual call duration is zero."
            }
            val end =
                Math.addExact(
                    source.start,
                    if (source.seconds == 0L) 60000L else Math.multiplyExact(source.seconds, 1000L),
                )
            return CallEvent(
                "${source.direction}: $person",
                description,
                source.start,
                end,
                Objects.requireNonNull(timezone),
                "calltrack-dev://source/" + hash(source.key()),
            )
        }

        internal fun displayName(source: CallRecord): String? =
            when {
                !source.identityAllowed && source.presentationSupplied ->
                    when (source.numberPresentation) {
                        2 -> "Private number"
                        PAYPHONE_PRESENTATION -> "Payphone"
                        else -> "Unknown number"
                    }

                !source.identityAllowed -> "Private number"

                present(source.name) -> source.name

                present(source.number) -> source.number

                else -> "Unknown number"
            }

        // Java String.trim() semantics are part of the stored fingerprint contract.
        internal fun present(value: String?): Boolean = value?.any { it > ' ' } == true

        internal fun field(value: String?): String = value?.let { "${it.length}:$it" } ?: "-1:"

        internal fun hash(text: String): String {
            try {
                val bytes =
                    MessageDigest.getInstance("SHA-256")
                        .digest(text.toByteArray(StandardCharsets.UTF_8))
                return bytes.toHexString()
            } catch (e: NoSuchAlgorithmException) {
                throw AssertionError(e)
            }
        }
    }
}

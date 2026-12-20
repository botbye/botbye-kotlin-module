package com.botbye.protection.model

import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.databind.PropertyNamingStrategies
import com.fasterxml.jackson.databind.annotation.JsonNaming
import java.time.Duration
import java.time.Instant

/**
 * @throws IllegalArgumentException when [id] or [occurredAt] is a value the server would refuse. The server answers
 * such a request with `BLOCK` and a non-null `error`, which the SDK's fail-open fallback does not cover, so the event
 * is rejected here and nothing is sent.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy::class)
data class BotbyeEventInfo(
    val type: String,
    val status: BotbyeEventStatus,
    /**
     * Your id of the operation, 1 to 128 characters of `A-Z a-z 0-9 . _ : -`. An event with the same id, type
     * (compared case-insensitively) and status, sent again for the same project, is evaluated and answered as usual
     * but not counted in the metrics again while the server remembers the id: at least 24 hours.
     */
    val id: String? = null,
    /**
     * When the operation happened. Omitted, the server uses the time it received the event. Up to 5 minutes ahead of
     * that time the value is used as is; further ahead, the receive time is used instead. More than 24 hours in the
     * past, the event is evaluated and answered but not counted in the metrics.
     *
     * Must lie within [MAX_OCCURRED_AT_AGE] before and [MAX_OCCURRED_AT_LEAD] after the local clock.
     */
    val occurredAt: Instant? = null,
) {
    init {
        if (id != null) {
            require(ID_FORMAT.matches(id)) {
                "[BotBye] BotbyeEventInfo.id must be 1 to 128 characters of A-Z a-z 0-9 . _ : - " +
                    "(got ${id.length} characters); pass your operation id without spaces, slashes or non-ASCII characters"
            }
        }
        if (occurredAt != null) {
            val now = Instant.now()
            require(!occurredAt.isBefore(now - MAX_OCCURRED_AT_AGE) && !occurredAt.isAfter(now + MAX_OCCURRED_AT_LEAD)) {
                "[BotBye] BotbyeEventInfo.occurredAt must be at most 7 days before and 1 day after now " +
                    "(got ${occurredAt.toEpochMilli()} ms since epoch, now ${now.toEpochMilli()}); " +
                    "a value in seconds or microseconds instead of milliseconds is the usual cause"
            }
        }
    }

    companion object {
        private val ID_FORMAT = Regex("[A-Za-z0-9._:-]{1,128}")

        /** The server refuses an [occurredAt] older than this. A value within it is sent even when stale. */
        val MAX_OCCURRED_AT_AGE: Duration = Duration.ofDays(7)

        /** The server refuses an [occurredAt] further ahead than this. */
        val MAX_OCCURRED_AT_LEAD: Duration = Duration.ofDays(1)
    }
}

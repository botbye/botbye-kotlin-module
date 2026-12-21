package com.botbye.protection.model

import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.databind.PropertyNamingStrategies
import com.fasterxml.jackson.databind.annotation.JsonNaming
import java.time.Instant

/**
 * The SDK does not validate [id] or [occurredAt]. The server answers a request carrying a value it refuses with HTTP
 * 200, `BLOCK` and a non-null `error` (signal `evaluation_error`); the SDK's fail-open fallback does not apply to it.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy::class)
data class BotbyeEventInfo(
    val type: String,
    val status: BotbyeEventStatus,
    /**
     * Your id of the operation, 1 to 128 characters of `A-Z a-z 0-9 . _ : -`. An event with the same id, type
     * (compared case-insensitively) and status, sent again for the same project, is evaluated and answered as usual
     * but not counted in the metrics again while the server remembers the id: at least 24 hours. Any other value is
     * refused.
     */
    val id: String? = null,
    /**
     * When the operation happened. Omitted, the server uses the time it received the event. Up to 5 minutes ahead of
     * that time the value is used as is; further ahead, the receive time is used instead. More than 24 hours in the
     * past, the event is evaluated and answered but not counted in the metrics. More than 7 days in the past or more
     * than 1 day ahead, the request is refused; a value in seconds or microseconds instead of milliseconds is the usual
     * cause.
     */
    val occurredAt: Instant? = null,
)

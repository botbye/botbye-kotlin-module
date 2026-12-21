package com.botbye.protection.model

import com.botbye.common.ModuleInfo
import com.botbye.common.http.Headers
import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.databind.PropertyNamingStrategies
import com.fasterxml.jackson.databind.annotation.JsonAppend
import com.fasterxml.jackson.databind.annotation.JsonNaming
import java.time.Instant

/**
 * Combined Level 1+2: Bot validation + risk evaluation in a single call.
 * Use when there is no separate proxy — the middleware validates the token
 * and evaluates ATO/abuse risk in one request.
 */
@JsonAppend(attrs = [JsonAppend.Attr("server_key")])
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy::class)
data class BotbyeFullEvent(
    val request: BotbyeRequestInfo,
    val event: BotbyeEventInfo,
    val user: BotbyeUserInfo,
    val customFields: Map<String, String> = emptyMap(),
) : BotbyeEvent {
    companion object {
        private val INTEGRATION = BotbyeIntegrationInfo(
            moduleName = ModuleInfo.NAME,
            moduleVersion = ModuleInfo.VERSION,
        )

        operator fun invoke(
            ip: String,
            token: String,
            headers: Headers,
            user: BotbyeUserInfo,
            eventType: String,
            eventStatus: BotbyeEventStatus,
            requestMethod: String? = null,
            requestUri: String? = null,
            customFields: Map<String, String> = emptyMap(),
            eventId: String? = null,
            occurredAt: Instant? = null,
        ) = BotbyeFullEvent(
            request = BotbyeRequestInfo(
                ip = ip,
                token = token,
                headers = headers,
                requestMethod = requestMethod,
                requestUri = requestUri,
            ),
            event = BotbyeEventInfo(type = eventType, status = eventStatus, id = eventId, occurredAt = occurredAt),
            user = user,
            customFields = customFields,
        )
    }

    @field:JsonProperty("integration")
    val integration: BotbyeIntegrationInfo = INTEGRATION

    override val urlToken: String? get() = request.token
}

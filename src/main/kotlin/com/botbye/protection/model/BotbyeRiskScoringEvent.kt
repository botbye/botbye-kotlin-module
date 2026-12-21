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
 * Level 2: Risk evaluation (middleware, post-authentication).
 * Evaluates ATO/abuse risk using user context and dynamic metrics.
 * Bot score comes from Level 1 result ([botbyeResult]).
 */
@JsonAppend(attrs = [JsonAppend.Attr("server_key")])
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy::class)
data class BotbyeRiskScoringEvent(
    val request: BotbyeRequestInfo,
    val event: BotbyeEventInfo,
    val user: BotbyeUserInfo,
    val botbyeResult: String? = null,
    val customFields: Map<String, String> = emptyMap(),
) : BotbyeEvent {
    companion object {
        private val INTEGRATION = BotbyeIntegrationInfo(
            moduleName = ModuleInfo.NAME,
            moduleVersion = ModuleInfo.VERSION,
        )

        operator fun invoke(
            ip: String,
            headers: Headers,
            user: BotbyeUserInfo,
            eventType: String,
            eventStatus: BotbyeEventStatus,
            botbyeResult: String? = null,
            customFields: Map<String, String> = emptyMap(),
            eventId: String? = null,
            occurredAt: Instant? = null,
        ): BotbyeRiskScoringEvent {
            val hasResult = !botbyeResult.isNullOrBlank()

            return BotbyeRiskScoringEvent(
                request = BotbyeRequestInfo(ip = ip, headers = headers),
                event = BotbyeEventInfo(type = eventType, status = eventStatus, id = eventId, occurredAt = occurredAt),
                user = user,
                botbyeResult = if (hasResult) botbyeResult else null,
                customFields = customFields,
            )
        }
    }

    @field:JsonProperty("integration")
    val integration: BotbyeIntegrationInfo = INTEGRATION

    override val urlToken: String? get() = null
}

package com.botbye.protection

import com.botbye.common.http.BotbyeHttpClient
import com.botbye.common.http.BotbyeHttpRequest
import com.botbye.common.http.BotbyeHttpResponse
import com.botbye.common.http.Headers
import com.botbye.protection.model.BotbyeEventStatus
import com.botbye.protection.model.BotbyeFullEvent
import com.botbye.protection.model.BotbyeRiskScoringEvent
import com.botbye.protection.model.BotbyeUserInfo
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import kotlinx.coroutines.runBlocking
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals

class EvaluateEventBodyTest {
    private val sent = mutableListOf<BotbyeHttpRequest>()

    private val client = object : BotbyeHttpClient {
        override val type: String = "recording"

        override suspend fun call(request: BotbyeHttpRequest): BotbyeHttpResponse {
            sent += request

            return BotbyeHttpResponse(status = 200, headers = emptyMap(), body = "{}".toByteArray())
        }
    }

    private val botbye = Botbye(BotbyeConfig(serverKey = "00000000-0000-0000-0000-000000000000"), client)

    private val user = BotbyeUserInfo(accountId = "account-1")

    private val occurredAt = Instant.now().minus(Duration.ofHours(2))

    private fun sentEvent(): JsonNode = ObjectMapper().readTree(sent.last().body).get("event")

    @Test
    fun `a risk scoring event carries its id and occurrence time as epoch milliseconds`() {
        runBlocking {
            botbye.evaluate(
                BotbyeRiskScoringEvent(
                    ip = "188.57.14.206",
                    headers = Headers(emptyMap()),
                    user = user,
                    eventType = "DEPOSIT",
                    eventStatus = BotbyeEventStatus.SUCCESSFUL,
                    eventId = "tx-1",
                    occurredAt = occurredAt,
                ),
            )
        }

        assertEquals("tx-1", sentEvent().get("id").asText())
        assertEquals(occurredAt.toEpochMilli().toString(), sentEvent().get("occurred_at").textValue())
    }

    @Test
    fun `a full event carries its id and occurrence time`() {
        runBlocking {
            botbye.evaluate(
                BotbyeFullEvent(
                    ip = "188.57.14.206",
                    token = "token",
                    headers = Headers(emptyMap()),
                    user = user,
                    eventType = "WITHDRAWAL",
                    eventStatus = BotbyeEventStatus.ATTEMPTED,
                    eventId = "tx-2",
                    occurredAt = occurredAt,
                ),
            )
        }

        assertEquals("tx-2", sentEvent().get("id").asText())
        assertEquals(occurredAt.toEpochMilli().toString(), sentEvent().get("occurred_at").textValue())
    }

    @Test
    fun `an event without them sends neither field`() {
        runBlocking {
            botbye.evaluate(
                BotbyeRiskScoringEvent(
                    ip = "188.57.14.206",
                    headers = Headers(emptyMap()),
                    user = user,
                    eventType = "LOGIN",
                    eventStatus = BotbyeEventStatus.SUCCESSFUL,
                ),
            )
        }

        assertEquals(listOf("type", "status"), sentEvent().fieldNames().asSequence().toList())
    }

    @Test
    fun `an id outside the server format is sent as is`() {
        runBlocking {
            botbye.evaluate(
                BotbyeRiskScoringEvent(
                    ip = "188.57.14.206",
                    headers = Headers(emptyMap()),
                    user = user,
                    eventType = "DEPOSIT",
                    eventStatus = BotbyeEventStatus.SUCCESSFUL,
                    eventId = "tx/1",
                ),
            )
        }

        assertEquals("tx/1", sentEvent().get("id").asText())
    }
}

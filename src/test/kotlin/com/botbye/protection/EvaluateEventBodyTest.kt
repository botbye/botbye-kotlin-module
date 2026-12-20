package com.botbye.protection

import com.botbye.common.http.BotbyeHttpClient
import com.botbye.common.http.BotbyeHttpRequest
import com.botbye.common.http.BotbyeHttpResponse
import com.botbye.common.http.Headers
import com.botbye.protection.model.BotbyeEventInfo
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
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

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

    private fun riskEvent(eventId: String? = null, occurredAt: Instant? = null) =
        BotbyeRiskScoringEvent(
            ip = "188.57.14.206",
            headers = Headers(emptyMap()),
            user = user,
            eventType = "DEPOSIT",
            eventStatus = BotbyeEventStatus.SUCCESSFUL,
            eventId = eventId,
            occurredAt = occurredAt,
        )

    @Test
    fun `an id outside the server format is rejected before anything is sent`() {
        listOf("tx 1", "tx/1", "tx-ü", "", "a".repeat(129)).forEach { id ->
            val error = assertFailsWith<IllegalArgumentException>(id) {
                runBlocking { botbye.evaluate(riskEvent(eventId = id)) }
            }
            assertTrue(error.message!!.contains("BotbyeEventInfo.id"))
        }

        assertTrue(sent.none { it.url.contains("/evaluate") })
    }

    @Test
    fun `an id at the format bounds is accepted`() {
        runBlocking { botbye.evaluate(riskEvent(eventId = "A-z_0.9:" + "x".repeat(120))) }
        runBlocking { botbye.evaluate(riskEvent(eventId = "x")) }

        assertEquals("x", sentEvent().get("id").asText())
    }

    @Test
    fun `a time the server would refuse is rejected before anything is sent`() {
        val now = Instant.now()

        listOf(
            now.minus(Duration.ofDays(8)),
            now.plus(Duration.ofDays(2)),
            Instant.ofEpochMilli(now.epochSecond),
        ).forEach { time ->
            val error = assertFailsWith<IllegalArgumentException>(time.toString()) {
                runBlocking { botbye.evaluate(riskEvent(occurredAt = time)) }
            }
            assertTrue(error.message!!.contains("BotbyeEventInfo.occurredAt"))
        }

        assertTrue(sent.none { it.url.contains("/evaluate") })
    }

    @Test
    fun `a time just inside the refusal bounds is sent`() {
        val now = Instant.now()
        val margin = Duration.ofMinutes(1)

        listOf(
            now.minus(BotbyeEventInfo.MAX_OCCURRED_AT_AGE).plus(margin),
            now.plus(BotbyeEventInfo.MAX_OCCURRED_AT_LEAD).minus(margin),
        ).forEach { time ->
            runBlocking { botbye.evaluate(riskEvent(occurredAt = time)) }

            assertEquals(time.toEpochMilli().toString(), sentEvent().get("occurred_at").textValue())
        }
    }
}

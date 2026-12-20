package id.andreasmlbngaol.agent

import id.andreasmlbngaol.agent.data.model.AgentMode
import id.andreasmlbngaol.agent.data.model.EffortLevel
import id.andreasmlbngaol.agent.data.model.MessageRecord
import id.andreasmlbngaol.agent.data.model.ModelFamily
import id.andreasmlbngaol.agent.data.model.ServerSettings
import id.andreasmlbngaol.agent.data.model.WsEventEnvelope
import id.andreasmlbngaol.agent.data.model.formatResetCountdown
import id.andreasmlbngaol.agent.data.model.formatUsedPercent
import id.andreasmlbngaol.agent.data.model.normalizeServerUrl
import id.andreasmlbngaol.agent.data.model.parseIsoUtcToEpochSeconds
import id.andreasmlbngaol.agent.data.model.parseUsagePercent
import id.andreasmlbngaol.agent.data.model.parseUsedFraction
import id.andreasmlbngaol.agent.data.model.resolveFamilyAndEffort
import id.andreasmlbngaol.agent.data.model.resolveVariantModelId
import id.andreasmlbngaol.agent.data.model.toWebSocketUrl
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ApiModelsTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun normalizesServerAndWebSocketUrls() {
        assertEquals("https://agent.example.com", normalizeServerUrl("agent.example.com/"))
        assertEquals("wss://agent.example.com/api/v1/ws", toWebSocketUrl("https://agent.example.com/"))
        assertEquals("ws://127.0.0.1:8787/api/v1/ws", toWebSocketUrl("http://127.0.0.1:8787"))
    }

    @Test
    fun parsesServerSettingsJson() {
        val raw = """
            {
              "default_mode": "accept-edits",
              "default_sandbox": false,
              "default_model": "gemini-4-neon-high",
              "default_effort": "high",
              "allow_auto_mode": true,
              "totp_enabled": false,
              "run_timeout_secs": 600,
              "agy_no_server": true
            }
        """.trimIndent()
        val parsed = json.decodeFromString<ServerSettings>(raw)
        assertEquals(AgentMode.ACCEPT_EDITS, parsed.defaultMode)
        assertFalse(parsed.defaultSandbox)
        assertEquals("gemini-4-neon-high", parsed.defaultModel)
        assertEquals(EffortLevel.HIGH, parsed.defaultEffort)
        assertTrue(parsed.allowAutoMode)
    }

    @Test
    fun parsesMessageWithToolsAndDeniedActions() {
        val raw = """
            {
              "seq": 2,
              "id": "msg-1",
              "session_id": "sess-1",
              "run_id": "run-1",
              "role": "assistant",
              "content": "Done",
              "tool_events": [
                {
                  "step_index": 1,
                  "tool_name": "run_command",
                  "state": "ERROR",
                  "duration_seconds": 0.4,
                  "output": "denied"
                }
              ],
              "denied_actions": [
                { "action": "command", "display_name": "Bash" }
              ],
              "created_at": "2026-12-20T17:00:00Z"
            }
        """.trimIndent()
        val msg = json.decodeFromString<MessageRecord>(raw)
        assertEquals(1, msg.toolEvents.size)
        assertEquals("run_command", msg.toolEvents[0].toolName)
        assertEquals("Bash", msg.deniedActions[0].displayName)
    }

    @Test
    fun parsesWsDeltaEnvelope() {
        val raw = """{"event":"message.delta","session_id":"s1","run_id":"r1","data":{"step_index":2,"text":"hi"}}"""
        val ev = json.decodeFromString<WsEventEnvelope>(raw)
        assertEquals("message.delta", ev.event)
        assertEquals("s1", ev.sessionId)
        assertEquals("hi", ev.data["text"]?.jsonPrimitive?.contentOrNull)
    }

    @Test
    fun resolvesModelFamiliesAndEfforts() {
        val families = listOf(
            ModelFamily(
                id = "gemini-helium",
                label = "Gemini Helium",
                efforts = listOf("low", "medium", "high", "xhigh"),
                variants = mapOf(
                    "low" to "gemini-helium-low",
                    "medium" to "gemini-helium-medium",
                    "high" to "gemini-helium-high",
                    "xhigh" to "gemini-helium-xhigh",
                ),
            ),
            ModelFamily(
                id = "gemini-pro-orchestrator-neon",
                label = "Orchestrator (Neon)",
            ),
        )
        val (fam, effort) = resolveFamilyAndEffort("gemini-helium-high", families)
        assertEquals("gemini-helium", fam?.id)
        assertEquals("high", effort)
        assertEquals("gemini-helium-medium", resolveVariantModelId(fam, "medium"))
        assertEquals("gemini-pro-orchestrator-neon", resolveVariantModelId(families[1], "high"))
    }

    @Test
    fun parsesUsagePercentAndCountdown() {
        assertEquals(0.75f, parseUsagePercent("75%"))
        assertEquals(0.25f, parseUsedFraction("75%"))
        assertEquals(0.0f, parseUsedFraction("100%"))
        assertEquals(1.0f, parseUsedFraction("0%"))
        assertEquals("0%", formatUsedPercent("100%"))
        assertEquals("25%", formatUsedPercent("75%"))
        assertEquals("100%", formatUsedPercent("0%"))
        val start = parseIsoUtcToEpochSeconds("2026-12-20T17:00:00Z")!!
        assertEquals("resets in 3h 45m", formatResetCountdown("2026-12-20T20:45:00Z", start))
        assertEquals("resets in 2d 1h", formatResetCountdown("2026-12-22T18:00:00Z", start))
    }
}

package id.andreasmlbngaol.agent.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

@Serializable
enum class AgentMode(val wireValue: String, val label: String, val description: String) {
    @SerialName("plan")
    PLAN("plan", "Plan", "Read-only planning, asks before running commands"),

    @SerialName("accept-edits")
    ACCEPT_EDITS("accept-edits", "Accept Edits", "Allows file edits inside workspace"),

    @SerialName("auto")
    AUTO("auto", "Auto", "Full autonomous tool execution");

    companion object {
        fun fromWire(value: String?): AgentMode =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: PLAN
    }
}

@Serializable
enum class EffortLevel(val wireValue: String, val label: String) {
    @SerialName("none")
    NONE("none", "None"),

    @SerialName("low")
    LOW("low", "Low"),

    @SerialName("medium")
    MEDIUM("medium", "Medium"),

    @SerialName("high")
    HIGH("high", "High"),

    @SerialName("xhigh")
    XHIGH("xhigh", "XHigh"),

    @SerialName("max")
    MAX("max", "Max");
}

@Serializable
data class ApiErrorEnvelope(
    val error: ApiErrorBody,
)

@Serializable
data class ApiErrorBody(
    val code: String,
    val message: String,
)

@Serializable
data class HealthResponse(
    val ok: Boolean,
    val version: String,
    val busy: Boolean = false,
    @SerialName("active_run_id")
    val activeRunId: String? = null,
)

@Serializable
data class PairRequest(
    val code: String,
    @SerialName("device_name")
    val deviceName: String,
    @SerialName("totp_code")
    val totpCode: String? = null,
)

@Serializable
data class PairResponse(
    @SerialName("device_id")
    val deviceId: String,
    @SerialName("device_name")
    val deviceName: String,
    @SerialName("access_token")
    val accessToken: String,
    @SerialName("access_expires_at")
    val accessExpiresAt: String,
    @SerialName("refresh_token")
    val refreshToken: String,
    @SerialName("refresh_expires_at")
    val refreshExpiresAt: String,
)

@Serializable
data class TokenRequest(
    @SerialName("refresh_token")
    val refreshToken: String,
)

@Serializable
data class TokenResponse(
    @SerialName("device_id")
    val deviceId: String,
    @SerialName("access_token")
    val accessToken: String,
    @SerialName("access_expires_at")
    val accessExpiresAt: String,
    @SerialName("refresh_token")
    val refreshToken: String,
    @SerialName("refresh_expires_at")
    val refreshExpiresAt: String,
)

@Serializable
data class AuthStatusResponse(
    @SerialName("device_id")
    val deviceId: String,
    @SerialName("device_name")
    val deviceName: String,
    @SerialName("totp_enabled")
    val totpEnabled: Boolean,
    @SerialName("default_mode")
    val defaultMode: AgentMode,
    @SerialName("default_sandbox")
    val defaultSandbox: Boolean,
    @SerialName("default_model")
    val defaultModel: String? = null,
    @SerialName("default_effort")
    val defaultEffort: EffortLevel? = null,
    @SerialName("allow_auto_mode")
    val allowAutoMode: Boolean = true,
    @SerialName("skip_permissions")
    val skipPermissions: Boolean = false,
)

@Serializable
data class ServerSettings(
    @SerialName("default_mode")
    val defaultMode: AgentMode = AgentMode.AUTO,
    @SerialName("default_sandbox")
    val defaultSandbox: Boolean = false,
    @SerialName("default_model")
    val defaultModel: String? = null,
    @SerialName("default_effort")
    val defaultEffort: EffortLevel? = null,
    @SerialName("system_prompt")
    val systemPrompt: String? = null,
    @SerialName("skip_permissions")
    val skipPermissions: Boolean = true,
    @SerialName("allow_auto_mode")
    val allowAutoMode: Boolean = true,
    @SerialName("totp_enabled")
    val totpEnabled: Boolean = false,
    @SerialName("run_timeout_secs")
    val runTimeoutSecs: Long = 600,
    @SerialName("agy_no_server")
    val agyNoServer: Boolean = true,
)

@Serializable
data class PatchSettingsRequest(
    @SerialName("default_mode")
    val defaultMode: AgentMode? = null,
    @SerialName("default_sandbox")
    val defaultSandbox: Boolean? = null,
    @SerialName("default_model")
    val defaultModel: String? = null,
    @SerialName("default_effort")
    val defaultEffort: EffortLevel? = null,
)

@Serializable
data class WsTicketResponse(
    val ticket: String,
    @SerialName("expires_at")
    val expiresAt: String,
)

@Serializable
data class DeviceRecord(
    val id: String,
    val name: String,
    @SerialName("created_at")
    val createdAt: String,
    @SerialName("last_seen_at")
    val lastSeenAt: String,
    @SerialName("refresh_expires_at")
    val refreshExpiresAt: String,
    @SerialName("revoked_at")
    val revokedAt: String? = null,
)

@Serializable
data class DevicesResponse(
    val devices: List<DeviceRecord>,
)

@Serializable
data class WorkspaceInfo(
    val name: String,
    val path: String,
)

@Serializable
data class WorkspacesResponse(
    val root: String,
    val workspaces: List<WorkspaceInfo>,
)

@Serializable
data class CreateWorkspaceRequest(
    val name: String,
)

@Serializable
data class WorkspaceCreatedResponse(
    val workspace: WorkspaceInfo,
)

@Serializable
data class ModelInfo(
    val id: String,
    val label: String,
)

@Serializable
data class ModelFamily(
    val id: String,
    val label: String,
    val efforts: List<String> = emptyList(),
    val variants: Map<String, String> = emptyMap(),
)

@Serializable
data class ModelsResponse(
    val models: List<ModelInfo> = emptyList(),
    val families: List<ModelFamily> = emptyList(),
)

private val EFFORT_DISPLAY_LABELS = mapOf(
    "none" to "None",
    "low" to "Low",
    "medium" to "Medium",
    "high" to "High",
    "xhigh" to "XHigh",
    "max" to "Max",
)

fun effortDisplayLabel(effort: String): String =
    EFFORT_DISPLAY_LABELS[effort.lowercase()] ?: effort.replaceFirstChar { it.uppercase() }

fun resolveFamilyAndEffort(
    modelId: String?,
    families: List<ModelFamily>,
): Pair<ModelFamily?, String?> {
    if (modelId.isNullOrBlank()) return null to null
    for (fam in families) {
        if (fam.id == modelId) return fam to null
        val match = fam.variants.entries.firstOrNull { it.value == modelId }
        if (match != null) return fam to match.key
    }
    return null to null
}

fun defaultEffortForFamily(family: ModelFamily, preferred: String? = null): String? {
    if (family.efforts.isEmpty()) return null
    if (preferred != null && family.efforts.contains(preferred)) return preferred
    return family.efforts.firstOrNull { it == "medium" }
        ?: family.efforts.firstOrNull { it == "high" }
        ?: family.efforts.first()
}

fun resolveVariantModelId(family: ModelFamily?, effort: String?): String? {
    if (family == null) return null
    if (family.variants.isEmpty()) return family.id
    val chosen = defaultEffortForFamily(family, effort) ?: return family.id
    return family.variants[chosen] ?: family.id
}

fun parseUsagePercent(remaining: String): Float? {
    val numeric = remaining.trim().removeSuffix("%").trim().toFloatOrNull() ?: return null
    return (numeric / 100f).coerceIn(0f, 1f)
}

/**
 * Converts a server-reported remaining percentage (e.g. "73%") into a consumed usage
 * fraction in 0f..1f (e.g. 0.27f).
 */
fun parseUsedFraction(remaining: String): Float? =
    parseUsagePercent(remaining)?.let { (1f - it).coerceIn(0f, 1f) }

/**
 * Formats a server-reported remaining percentage as consumed usage percent (e.g. "100%" -> "0%").
 */
fun formatUsedPercent(remaining: String): String {
    val used = parseUsedFraction(remaining) ?: return remaining
    return "${kotlin.math.round(used * 100f).toInt()}%"
}

fun shortWindowLabel(window: String): String {
    val lower = window.lowercase()
    return when {
        "five hour" in lower || "5 hour" in lower || "5h" in lower -> "5h"
        "week" in lower -> "Weekly"
        else -> window.removeSuffix(" Limit Remaining").trim()
    }
}

fun shortGroupLabel(group: String): String {
    val lower = group.lowercase()
    return when {
        "gemini" in lower -> "Gemini"
        "claude" in lower || "gpt" in lower -> "Claude / GPT"
        else -> group
    }
}

fun parseIsoUtcToEpochSeconds(iso: String): Long? {
    // Expected format: YYYY-MM-DDTHH:MM:SSZ (optional fractional seconds ignored)
    val match = Regex("^(\\d{4})-(\\d{2})-(\\d{2})T(\\d{2}):(\\d{2}):(\\d{2})(?:\\.\\d+)?Z$")
        .matchEntire(iso.trim()) ?: return null
    val year = match.groupValues[1].toLongOrNull() ?: return null
    val month = match.groupValues[2].toIntOrNull() ?: return null
    val day = match.groupValues[3].toLongOrNull() ?: return null
    val hour = match.groupValues[4].toLongOrNull() ?: return null
    val minute = match.groupValues[5].toLongOrNull() ?: return null
    val second = match.groupValues[6].toLongOrNull() ?: return null
    if (month !in 1..12 || day !in 1..31 || hour !in 0..23 || minute !in 0..59 || second !in 0..59) {
        return null
    }
    val days = daysFromCivil(year, month, day)
    return days * 86_400L + hour * 3_600L + minute * 60L + second
}

// Howard Hinnant's civil-from-days inverse algorithm (proleptic Gregorian calendar).
private fun daysFromCivil(yRaw: Long, m: Int, d: Long): Long {
    val y = if (m <= 2) yRaw - 1 else yRaw
    val era = if (y >= 0) y / 400 else (y - 399) / 400
    val yoe = y - era * 400
    val mp = if (m > 2) m - 3 else m + 9
    val doy = (153L * mp + 2L) / 5L + d - 1L
    val doe = yoe * 365L + yoe / 4L - yoe / 100L + doy
    return era * 146_097L + doe - 719_468L
}

fun formatResetCountdown(resetAtIso: String?, nowEpochSecs: Long): String? {
    if (resetAtIso.isNullOrBlank()) return null
    val target = parseIsoUtcToEpochSeconds(resetAtIso) ?: return null
    val diff = target - nowEpochSecs
    if (diff <= 0L) return "resetting soon"
    val days = diff / 86_400L
    val hours = (diff % 86_400L) / 3_600L
    val minutes = (diff % 3_600L) / 60L
    return when {
        days > 0L -> "resets in ${days}d ${hours}h"
        hours > 0L -> "resets in ${hours}h ${minutes}m"
        else -> "resets in ${minutes.coerceAtLeast(1L)}m"
    }
}

@Serializable
data class UsageEntry(
    val group: String,
    val window: String,
    val remaining: String,
    @SerialName("reset_at")
    val resetAt: String? = null,
)

@Serializable
data class UsageResponse(
    val usage: List<UsageEntry>,
)

@Serializable
data class SessionRecord(
    val id: String,
    val title: String,
    val workspace: String,
    @SerialName("conversation_id")
    val conversationId: String? = null,
    val model: String? = null,
    val mode: AgentMode = AgentMode.PLAN,
    val effort: EffortLevel? = null,
    val sandbox: Boolean = true,
    @SerialName("created_at")
    val createdAt: String,
    @SerialName("updated_at")
    val updatedAt: String,
    @SerialName("active_run_id")
    val activeRunId: String? = null,
    @SerialName("last_message_preview")
    val lastMessagePreview: String? = null,
)

@Serializable
data class SessionsResponse(
    val sessions: List<SessionRecord>,
)

@Serializable
data class SessionEnvelope(
    val session: SessionRecord,
)

@Serializable
data class CreateSessionRequest(
    val workspace: String,
    val title: String? = null,
    val model: String? = null,
    val mode: AgentMode? = null,
    val effort: EffortLevel? = null,
    val sandbox: Boolean? = null,
)

@Serializable
data class PatchSessionRequest(
    val title: String? = null,
    val model: String? = null,
    val mode: AgentMode? = null,
    val effort: EffortLevel? = null,
    val sandbox: Boolean? = null,
)

@Serializable
data class AttachmentRecord(
    val id: String,
    @SerialName("session_id")
    val sessionId: String,
    val filename: String,
    @SerialName("mime_type")
    val mimeType: String,
    @SerialName("size_bytes")
    val sizeBytes: Long,
    @SerialName("created_at")
    val createdAt: String,
)

@Serializable
data class AttachmentEnvelope(
    val attachment: AttachmentRecord,
)

@Serializable
data class MessageRecord(
    val seq: Long = 0,
    val id: String,
    @SerialName("session_id")
    val sessionId: String,
    @SerialName("run_id")
    val runId: String? = null,
    val role: String,
    val content: String,
    @SerialName("tool_events")
    val toolEvents: List<ToolEventData> = emptyList(),
    val attachments: List<AttachmentRecord> = emptyList(),
    val usage: JsonObject? = null,
    @SerialName("denied_actions")
    val deniedActions: List<DeniedAction> = emptyList(),
    @SerialName("created_at")
    val createdAt: String,
)

@Serializable
data class ToolEventData(
    @SerialName("step_index")
    val stepIndex: Long? = null,
    @SerialName("tool_name")
    val toolName: String = "tool",
    val state: String? = null,
    @SerialName("duration_seconds")
    val durationSeconds: Double? = null,
    val parameters: JsonElement? = null,
    val output: JsonElement? = null,
    val error: JsonElement? = null,
)

@Serializable
data class DeniedAction(
    val action: String = "",
    @SerialName("display_name")
    val displayName: String = "",
)

@Serializable
data class MessagesResponse(
    val messages: List<MessageRecord>,
)

@Serializable
data class PostMessageRequest(
    val prompt: String,
    @SerialName("attachment_ids")
    val attachmentIds: List<String> = emptyList(),
    val model: String? = null,
    val mode: AgentMode? = null,
    val effort: EffortLevel? = null,
    val sandbox: Boolean? = null,
)

@Serializable
data class RunRecord(
    val id: String,
    @SerialName("session_id")
    val sessionId: String,
    val status: String,
    val model: String? = null,
    val mode: AgentMode = AgentMode.PLAN,
    val effort: EffortLevel? = null,
    val sandbox: Boolean = true,
    @SerialName("started_at")
    val startedAt: String,
    @SerialName("finished_at")
    val finishedAt: String? = null,
    @SerialName("exit_code")
    val exitCode: Int? = null,
    @SerialName("error_message")
    val errorMessage: String? = null,
    @SerialName("denied_actions")
    val deniedActions: List<DeniedAction> = emptyList(),
    val usage: JsonObject? = null,
    @SerialName("num_turns")
    val numTurns: Long? = null,
)

@Serializable
data class StartRunResponse(
    @SerialName("session_id")
    val sessionId: String,
    val run: RunRecord,
    @SerialName("user_message")
    val userMessage: MessageRecord,
)

@Serializable
data class CancelRunResponse(
    val ok: Boolean,
    @SerialName("run_id")
    val runId: String,
    val signalled: Boolean,
)

@Serializable
data class WsEventEnvelope(
    val event: String,
    val ts: String? = null,
    @SerialName("session_id")
    val sessionId: String? = null,
    @SerialName("run_id")
    val runId: String? = null,
    val data: JsonObject = JsonObject(emptyMap()),
)

fun normalizeServerUrl(input: String): String {
    var trimmed = input.trim().trimEnd('/')
    if (trimmed.isEmpty()) return ""
    if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
        trimmed = "https://$trimmed"
    }
    return trimmed
}

fun toWebSocketUrl(httpBaseUrl: String): String {
    val normalized = normalizeServerUrl(httpBaseUrl)
    return when {
        normalized.startsWith("https://") -> "wss://" + normalized.removePrefix("https://") + "/api/v1/ws"
        normalized.startsWith("http://") -> "ws://" + normalized.removePrefix("http://") + "/api/v1/ws"
        else -> "wss://$normalized/api/v1/ws"
    }
}

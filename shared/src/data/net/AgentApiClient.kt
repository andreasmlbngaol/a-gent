package id.andreasmlbngaol.agent.data.net

import id.andreasmlbngaol.agent.createPlatformHttpClient
import id.andreasmlbngaol.agent.data.model.*
import id.andreasmlbngaol.agent.data.storage.SecureStore
import id.andreasmlbngaol.agent.data.storage.StoredSessionCredentials
import id.andreasmlbngaol.agent.percentEncodeUtf8
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.timeout
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

class ApiException(
    val statusCode: Int,
    val code: String,
    override val message: String,
) : Exception(message)

enum class ConnectionState {
    OFFLINE,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
}

class AgentApiClient(
    private val secureStore: SecureStore,
    private val onSessionExpired: () -> Unit,
) {
    val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = false
    }

    private val refreshMutex = Mutex()

    private val client: HttpClient = createPlatformHttpClient(json)

    fun currentCredentials(): StoredSessionCredentials? = secureStore.load()

    suspend fun health(serverUrl: String): HealthResponse {
        val base = normalizeServerUrl(serverUrl)
        val res = client.get("$base/api/v1/health")
        return decodeOrThrow(res)
    }

    suspend fun pair(
        serverUrl: String,
        code: String,
        deviceName: String,
        totpCode: String?,
    ): StoredSessionCredentials {
        val base = normalizeServerUrl(serverUrl)
        val res = client.post("$base/api/v1/pair") {
            contentType(ContentType.Application.Json)
            setBody(
                PairRequest(
                    code = code.trim(),
                    deviceName = deviceName.trim(),
                    totpCode = totpCode?.trim()?.takeIf { it.isNotEmpty() },
                )
            )
        }
        val pair: PairResponse = decodeOrThrow(res)
        val creds = StoredSessionCredentials(
            serverUrl = base,
            deviceId = pair.deviceId,
            deviceName = pair.deviceName,
            accessToken = pair.accessToken,
            accessExpiresAt = pair.accessExpiresAt,
            refreshToken = pair.refreshToken,
            refreshExpiresAt = pair.refreshExpiresAt,
        )
        secureStore.save(creds)
        return creds
    }

    suspend fun authStatus(): AuthStatusResponse =
        authorizedGet("/api/v1/auth/status")

    suspend fun getSettings(): ServerSettings =
        authorizedGet("/api/v1/settings")

    suspend fun patchSettings(
        defaultMode: AgentMode? = null,
        defaultSandbox: Boolean? = null,
        updateModel: Boolean = false,
        defaultModel: String? = null,
        updateEffort: Boolean = false,
        defaultEffort: EffortLevel? = null,
        updateSystemPrompt: Boolean = false,
        systemPrompt: String? = null,
    ): ServerSettings {
        val body = buildJsonObject {
            if (defaultMode != null) put("default_mode", JsonPrimitive(defaultMode.wireValue))
            if (defaultSandbox != null) put("default_sandbox", JsonPrimitive(defaultSandbox))
            if (updateModel) {
                put("default_model", defaultModel?.takeIf { it.isNotBlank() }?.let(::JsonPrimitive) ?: JsonNull)
            }
            if (updateEffort) {
                put("default_effort", defaultEffort?.let { JsonPrimitive(it.wireValue) } ?: JsonNull)
            }
            if (updateSystemPrompt) {
                put("system_prompt", systemPrompt?.trim()?.takeIf { it.isNotEmpty() }?.let(::JsonPrimitive) ?: JsonNull)
            }
        }
        return authorizedPatch("/api/v1/settings", body)
    }

    suspend fun logout() {
        try {
            val creds = secureStore.load() ?: return
            client.post("${creds.serverUrl}/api/v1/auth/logout") {
                header(HttpHeaders.Authorization, "Bearer ${creds.accessToken}")
            }
        } catch (_: Throwable) {
            // Best-effort logout before clearing local credentials.
        }
        secureStore.clear()
    }

    suspend fun listDevices(): List<DeviceRecord> =
        authorizedGet<DevicesResponse>("/api/v1/devices").devices

    suspend fun revokeDevice(deviceId: String) {
        authorizedDelete("/api/v1/devices/$deviceId")
    }

    suspend fun listWorkspaces(): WorkspacesResponse =
        authorizedGet("/api/v1/workspaces")

    suspend fun createWorkspace(name: String): WorkspaceInfo =
        authorizedPost<CreateWorkspaceRequest, WorkspaceCreatedResponse>(
            "/api/v1/workspaces",
            CreateWorkspaceRequest(name.trim()),
        ).workspace

    suspend fun fetchModels(refresh: Boolean = false): ModelsResponse {
        val path = if (refresh) "/api/v1/models?refresh=true" else "/api/v1/models"
        return authorizedGet(path)
    }

    suspend fun listUsage(refresh: Boolean = false): List<UsageEntry> {
        val path = if (refresh) "/api/v1/usage?refresh=true" else "/api/v1/usage"
        return authorizedGet<UsageResponse>(path).usage
    }

    suspend fun listSessions(): List<SessionRecord> =
        authorizedGet<SessionsResponse>("/api/v1/sessions").sessions

    suspend fun createSession(request: CreateSessionRequest): SessionRecord =
        authorizedPost<CreateSessionRequest, SessionEnvelope>("/api/v1/sessions", request).session

    suspend fun patchSession(
        sessionId: String,
        title: String? = null,
        mode: AgentMode? = null,
        sandbox: Boolean? = null,
        updateModel: Boolean = false,
        model: String? = null,
        updateEffort: Boolean = false,
        effort: EffortLevel? = null,
    ): SessionRecord {
        val body = buildJsonObject {
            if (title != null) put("title", JsonPrimitive(title.trim()))
            if (mode != null) put("mode", JsonPrimitive(mode.wireValue))
            if (sandbox != null) put("sandbox", JsonPrimitive(sandbox))
            if (updateModel) {
                put("model", model?.takeIf { it.isNotBlank() }?.let(::JsonPrimitive) ?: JsonNull)
            }
            if (updateEffort) {
                put("effort", effort?.let { JsonPrimitive(it.wireValue) } ?: JsonNull)
            }
        }
        return authorizedPatch<JsonObject, SessionEnvelope>("/api/v1/sessions/$sessionId", body).session
    }

    suspend fun deleteSession(sessionId: String) {
        authorizedDelete("/api/v1/sessions/$sessionId")
    }

    suspend fun listMessages(sessionId: String, limit: Int = 200): List<MessageRecord> =
        authorizedGet<MessagesResponse>("/api/v1/sessions/$sessionId/messages?limit=$limit").messages

    suspend fun postMessage(sessionId: String, request: PostMessageRequest): StartRunResponse =
        authorizedPost("/api/v1/sessions/$sessionId/messages", request)

    suspend fun uploadAttachment(
        sessionId: String,
        filename: String,
        mimeType: String,
        bytes: ByteArray,
    ): AttachmentRecord {
        val encodedName = percentEncodeUtf8(filename)
        val contentTypeVal = runCatching { ContentType.parse(mimeType) }
            .getOrDefault(ContentType.Application.OctetStream)
        return executeAuthorized<AttachmentEnvelope> { base, token ->
            client.post("$base/api/v1/sessions/$sessionId/attachments") {
                header(HttpHeaders.Authorization, "Bearer $token")
                header("X-File-Name", encodedName)
                contentType(contentTypeVal)
                timeout {
                    requestTimeoutMillis = 120_000
                }
                setBody(bytes)
            }
        }.attachment
    }

    suspend fun downloadAttachmentBytes(sessionId: String, attachmentId: String): ByteArray =
        executeAuthorized { base, token ->
            client.get("$base/api/v1/sessions/$sessionId/attachments/$attachmentId") {
                header(HttpHeaders.Authorization, "Bearer $token")
                timeout {
                    requestTimeoutMillis = 60_000
                }
            }
        }

    suspend fun cancelRun(runId: String): CancelRunResponse =
        authorizedPost<JsonObject, CancelRunResponse>("/api/v1/runs/$runId/cancel", buildJsonObject {})

    private suspend fun createWsTicket(): WsTicketResponse =
        authorizedPost("/api/v1/ws-ticket", buildJsonObject {})

    fun streamEvents(
        onStateChange: (ConnectionState) -> Unit,
    ): Flow<WsEventEnvelope> = channelFlow {
        var backoffMs = 1000L
        var firstAttempt = true

        while (isActive) {
            val creds = secureStore.load()
            if (creds == null) {
                onStateChange(ConnectionState.OFFLINE)
                return@channelFlow
            }
            onStateChange(if (firstAttempt) ConnectionState.CONNECTING else ConnectionState.RECONNECTING)
            firstAttempt = false

            try {
                val ticket = createWsTicket().ticket
                val wsUrl = toWebSocketUrl(creds.serverUrl)
                client.webSocket(urlString = wsUrl) {
                    val authPayload = buildJsonObject {
                        put("type", JsonPrimitive("auth"))
                        put("ticket", JsonPrimitive(ticket))
                    }
                    send(Frame.Text(authPayload.toString()))

                    val pingJob = launch {
                        while (isActive) {
                            delay(25_000)
                            try {
                                send(Frame.Text("""{"type":"ping"}"""))
                            } catch (_: Throwable) {
                                // Socket closing; outer loop handles reconnect.
                            }
                        }
                    }

                    try {
                        for (frame in incoming) {
                            if (frame !is Frame.Text) continue
                            val parsed = runCatching {
                                json.decodeFromString<WsEventEnvelope>(frame.readText())
                            }.getOrNull() ?: continue

                            if (parsed.event == "auth.ok") {
                                backoffMs = 1000L
                                onStateChange(ConnectionState.CONNECTED)
                            }
                            if (parsed.event == "pong") continue
                            send(parsed)
                        }
                    } finally {
                        pingJob.cancel()
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (ae: ApiException) {
                if (ae.statusCode == 401) {
                    onStateChange(ConnectionState.OFFLINE)
                    return@channelFlow
                }
            } catch (_: Throwable) {
                // Reconnect with backoff.
            }

            onStateChange(ConnectionState.RECONNECTING)
            delay(backoffMs)
            backoffMs = (backoffMs * 2).coerceAtMost(15_000L)
        }
    }

    private suspend inline fun <reified T> authorizedGet(path: String): T =
        executeAuthorized { base, token ->
            client.get("$base$path") {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
        }

    private suspend inline fun <reified Req, reified Res> authorizedPost(path: String, body: Req): Res =
        executeAuthorized { base, token ->
            client.post("$base$path") {
                header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        }

    private suspend inline fun <reified Req, reified Res> authorizedPatch(path: String, body: Req): Res =
        executeAuthorized { base, token ->
            client.patch("$base$path") {
                header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        }

    private suspend fun authorizedDelete(path: String) {
        executeAuthorized<Unit> { base, token ->
            client.delete("$base$path") {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
        }
    }

    private suspend inline fun <reified T> executeAuthorized(
        crossinline block: suspend (baseUrl: String, accessToken: String) -> HttpResponse,
    ): T {
        val creds = secureStore.load()
            ?: throw ApiException(401, "not_paired", "No paired device credentials found")
        var response = block(creds.serverUrl, creds.accessToken)
        if (response.status == HttpStatusCode.Unauthorized) {
            val refreshed = refreshTokens(creds.accessToken)
            if (refreshed != null) {
                response = block(refreshed.serverUrl, refreshed.accessToken)
            } else {
                onSessionExpired()
                throw ApiException(401, "session_expired", "Session expired or revoked; please pair again")
            }
        }
        return decodeOrThrow(response)
    }

    private suspend fun refreshTokens(failedAccessToken: String): StoredSessionCredentials? =
        refreshMutex.withLock {
            val current = secureStore.load() ?: return@withLock null
            // Another coroutine already rotated the token while we were waiting on the mutex.
            if (current.accessToken != failedAccessToken) {
                return@withLock current
            }
            val res = runCatching {
                client.post("${current.serverUrl}/api/v1/token") {
                    contentType(ContentType.Application.Json)
                    setBody(TokenRequest(current.refreshToken))
                }
            }.getOrNull() ?: return@withLock null

            if (res.status != HttpStatusCode.OK) {
                if (res.status == HttpStatusCode.Unauthorized) {
                    secureStore.clear()
                }
                return@withLock null
            }

            val rotated = runCatching { res.body<TokenResponse>() }.getOrNull() ?: return@withLock null
            val updated = current.copy(
                accessToken = rotated.accessToken,
                accessExpiresAt = rotated.accessExpiresAt,
                refreshToken = rotated.refreshToken,
                refreshExpiresAt = rotated.refreshExpiresAt,
            )
            secureStore.save(updated)
            updated
        }

    private suspend inline fun <reified T> decodeOrThrow(response: HttpResponse): T {
        if (response.status.value in 200..299) {
            if (T::class == Unit::class) {
                @Suppress("UNCHECKED_CAST")
                return Unit as T
            }
            return response.body()
        }
        val raw = runCatching { response.bodyAsText() }.getOrDefault("")
        val parsed = runCatching { json.decodeFromString<ApiErrorEnvelope>(raw) }.getOrNull()
        val code = parsed?.error?.code ?: "http_${response.status.value}"
        val message = parsed?.error?.message ?: raw.ifBlank { response.status.description }
        throw ApiException(response.status.value, code, message)
    }

    fun close() {
        client.close()
    }
}

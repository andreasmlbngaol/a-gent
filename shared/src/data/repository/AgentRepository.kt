package id.andreasmlbngaol.agent.data.repository

import id.andreasmlbngaol.agent.PickedAttachment
import id.andreasmlbngaol.agent.generateLocalId
import id.andreasmlbngaol.agent.data.model.*
import id.andreasmlbngaol.agent.data.net.AgentApiClient
import id.andreasmlbngaol.agent.data.net.ApiException
import id.andreasmlbngaol.agent.data.net.ConnectionState
import id.andreasmlbngaol.agent.data.storage.SecureStore
import id.andreasmlbngaol.agent.data.storage.StoredSessionCredentials
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

private const val MAX_ATTACHMENT_BYTES = 25L * 1024L * 1024L
private const val MAX_ATTACHMENTS_PER_MESSAGE = 10

data class PendingAttachment(
    val localId: String,
    val sessionId: String,
    val filename: String,
    val mimeType: String,
    val sizeBytes: Long,
    val previewBytes: ByteArray? = null,
    val uploaded: AttachmentRecord? = null,
    val isUploading: Boolean = true,
    val error: String? = null,
)

data class StreamingMessage(
    val sessionId: String,
    val runId: String,
    val stepIndex: Long? = null,
    val text: String = "",
    val tools: List<ToolEventData> = emptyList(),
    val status: String = "running",
    val errorMessage: String? = null,
)

data class AppUiState(
    val initialized: Boolean = false,
    val credentials: StoredSessionCredentials? = null,
    val connectionState: ConnectionState = ConnectionState.OFFLINE,
    val authStatus: AuthStatusResponse? = null,
    val serverSettings: ServerSettings = ServerSettings(),
    val workspaces: List<WorkspaceInfo> = emptyList(),
    val workspaceRoot: String = "",
    val models: List<ModelInfo> = emptyList(),
    val modelFamilies: List<ModelFamily> = emptyList(),
    val usage: List<UsageEntry> = emptyList(),
    val devices: List<DeviceRecord> = emptyList(),
    val sessions: List<SessionRecord> = emptyList(),
    val selectedSessionId: String? = null,
    val messages: List<MessageRecord> = emptyList(),
    val pendingAttachments: List<PendingAttachment> = emptyList(),
    val attachmentThumbnails: Map<String, ByteArray> = emptyMap(),
    val streaming: StreamingMessage? = null,
    val activeRunId: String? = null,
    val activeRunSessionId: String? = null,
    val isLoading: Boolean = false,
    val isPairing: Boolean = false,
    val isSending: Boolean = false,
    val isSavingSettings: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
) {
    val selectedSession: SessionRecord?
        get() = sessions.firstOrNull { it.id == selectedSessionId }

    val isPaired: Boolean
        get() = credentials != null
}

class AgentRepository(
    private val secureStore: SecureStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val wsJson = Json { ignoreUnknownKeys = true }

    private val _state = MutableStateFlow(AppUiState())
    val state: StateFlow<AppUiState> = _state.asStateFlow()

    private val api: AgentApiClient = AgentApiClient(
        secureStore = secureStore,
        onSessionExpired = { handleSessionExpired() },
    )

    private var wsJob: Job? = null
    private val inFlightThumbnails = mutableSetOf<String>()
    private val thumbnailMutex = Mutex()

    init {
        val creds = secureStore.load()
        _state.update { it.copy(initialized = true, credentials = creds) }
        if (creds != null) {
            bootstrapAfterAuth()
        }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun clearInfo() {
        _state.update { it.copy(infoMessage = null) }
    }

    fun pair(serverUrl: String, code: String, deviceName: String, totpCode: String?) {
        scope.launch {
            _state.update { it.copy(isPairing = true, errorMessage = null) }
            try {
                val creds = api.pair(serverUrl, code, deviceName, totpCode)
                _state.update { it.copy(credentials = creds, isPairing = false) }
                bootstrapAfterAuth()
            } catch (e: Throwable) {
                _state.update {
                    it.copy(
                        isPairing = false,
                        errorMessage = friendlyError(e),
                    )
                }
            }
        }
    }

    fun logout() {
        scope.launch {
            wsJob?.cancel()
            wsJob = null
            api.logout()
            _state.value = AppUiState(initialized = true, credentials = null)
        }
    }

    fun refreshAll() {
        if (_state.value.credentials == null) return
        scope.launch {
            loadCoreData()
            val sid = _state.value.selectedSessionId
            if (sid != null) {
                loadMessages(sid)
            }
        }
    }

    fun refreshUsageAndModels(forceRefresh: Boolean = true) {
        scope.launch {
            runCatching { api.fetchModels(refresh = forceRefresh) }
                .onSuccess { res ->
                    _state.update { it.copy(models = res.models, modelFamilies = res.families) }
                }
            runCatching { api.listUsage(refresh = forceRefresh) }
                .onSuccess { list -> _state.update { it.copy(usage = list) } }
                .onFailure { e -> _state.update { it.copy(errorMessage = friendlyError(e)) } }
        }
    }

    private fun refreshUsageQuietly() {
        scope.launch {
            runCatching { api.listUsage(refresh = true) }
                .onSuccess { list -> _state.update { it.copy(usage = list) } }
        }
    }

    fun refreshDevices() {
        scope.launch {
            runCatching { api.listDevices() }
                .onSuccess { list -> _state.update { it.copy(devices = list) } }
                .onFailure { e -> _state.update { it.copy(errorMessage = friendlyError(e)) } }
        }
    }

    fun revokeDevice(deviceId: String) {
        scope.launch {
            try {
                api.revokeDevice(deviceId)
                if (deviceId == _state.value.credentials?.deviceId) {
                    logout()
                    return@launch
                }
                val devices = api.listDevices()
                _state.update { it.copy(devices = devices, infoMessage = "Device revoked") }
            } catch (e: Throwable) {
                _state.update { it.copy(errorMessage = friendlyError(e)) }
            }
        }
    }

    fun selectSession(sessionId: String) {
        // Guard: clicking the already-selected session must not clear or reload it.
        if (_state.value.selectedSessionId == sessionId) return
        _state.update {
            it.copy(
                selectedSessionId = sessionId,
                messages = emptyList(),
                pendingAttachments = emptyList(),
                errorMessage = null,
            )
        }
        scope.launch {
            loadMessages(sessionId)
        }
    }

    fun createWorkspaceAndMaybeSelect(name: String, onCreated: (WorkspaceInfo) -> Unit) {
        scope.launch {
            try {
                val created = api.createWorkspace(name)
                val ws = api.listWorkspaces()
                _state.update {
                    it.copy(
                        workspaces = ws.workspaces,
                        workspaceRoot = ws.root,
                        infoMessage = "Workspace '${created.name}' created",
                    )
                }
                onCreated(created)
            } catch (e: Throwable) {
                _state.update { it.copy(errorMessage = friendlyError(e)) }
            }
        }
    }

    fun createSessionAndOpen(onDone: () -> Unit = {}) {
        val defaults = _state.value.serverSettings
        scope.launch {
            _state.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val created = api.createSession(
                    CreateSessionRequest(
                        workspace = ".",
                        title = null,
                        model = defaults.defaultModel?.takeIf { it.isNotBlank() },
                        mode = AgentMode.AUTO,
                        effort = defaults.defaultEffort,
                        sandbox = false,
                    )
                )
                val sessions = api.listSessions()
                _state.update {
                    it.copy(
                        sessions = sessions,
                        selectedSessionId = created.id,
                        messages = emptyList(),
                        isLoading = false,
                    )
                }
                onDone()
            } catch (e: Throwable) {
                _state.update { it.copy(isLoading = false, errorMessage = friendlyError(e)) }
            }
        }
    }

    fun deleteSession(sessionId: String) {
        scope.launch {
            try {
                api.deleteSession(sessionId)
                val sessions = api.listSessions()
                val nextSelected = if (_state.value.selectedSessionId == sessionId) {
                    sessions.firstOrNull()?.id
                } else {
                    _state.value.selectedSessionId
                }
                _state.update {
                    it.copy(
                        sessions = sessions,
                        selectedSessionId = nextSelected,
                        messages = if (nextSelected == null) emptyList() else it.messages,
                    )
                }
                if (nextSelected != null && nextSelected != sessionId) {
                    loadMessages(nextSelected)
                }
            } catch (e: Throwable) {
                _state.update { it.copy(errorMessage = friendlyError(e)) }
            }
        }
    }

    fun updateSessionControls(
        sessionId: String,
        mode: AgentMode? = null,
        sandbox: Boolean? = null,
        updateModel: Boolean = false,
        model: String? = null,
        updateEffort: Boolean = false,
        effort: EffortLevel? = null,
    ) {
        scope.launch {
            try {
                val updated = api.patchSession(
                    sessionId = sessionId,
                    mode = mode,
                    sandbox = sandbox,
                    updateModel = updateModel,
                    model = model,
                    updateEffort = updateEffort,
                    effort = effort,
                )
                _state.update { st ->
                    st.copy(
                        sessions = st.sessions.map { if (it.id == updated.id) updated else it },
                    )
                }
            } catch (e: Throwable) {
                _state.update { it.copy(errorMessage = friendlyError(e)) }
            }
        }
    }

    fun updateDefaultModelAndEffort(defaultModel: String?, defaultEffort: EffortLevel?) {
        scope.launch {
            _state.update { it.copy(isSavingSettings = true, errorMessage = null) }
            try {
                val updated = api.patchSettings(
                    updateModel = true,
                    defaultModel = defaultModel,
                    updateEffort = true,
                    defaultEffort = defaultEffort,
                )
                _state.update {
                    it.copy(
                        serverSettings = updated,
                        isSavingSettings = false,
                        infoMessage = "Default model saved",
                    )
                }
            } catch (e: Throwable) {
                _state.update {
                    it.copy(
                        isSavingSettings = false,
                        errorMessage = friendlyError(e),
                    )
                }
            }
        }
    }

    fun updateSystemPrompt(systemPrompt: String?) {
        scope.launch {
            _state.update { it.copy(isSavingSettings = true, errorMessage = null) }
            try {
                val updated = api.patchSettings(
                    updateSystemPrompt = true,
                    systemPrompt = systemPrompt,
                )
                _state.update {
                    it.copy(
                        serverSettings = updated,
                        isSavingSettings = false,
                        infoMessage = "System instructions saved",
                    )
                }
            } catch (e: Throwable) {
                _state.update {
                    it.copy(
                        isSavingSettings = false,
                        errorMessage = friendlyError(e),
                    )
                }
            }
        }
    }

    fun showError(message: String) {
        _state.update { it.copy(errorMessage = message) }
    }

    fun addAttachment(picked: PickedAttachment) {
        val session = _state.value.selectedSession
        if (session == null) {
            _state.update { it.copy(errorMessage = "Create or select a session first") }
            return
        }
        if (_state.value.pendingAttachments.size >= MAX_ATTACHMENTS_PER_MESSAGE) {
            _state.update { it.copy(errorMessage = "Maximum $MAX_ATTACHMENTS_PER_MESSAGE attachments per message") }
            return
        }
        if (picked.sizeBytes <= 0L) {
            _state.update { it.copy(errorMessage = "Selected file is empty") }
            return
        }
        if (picked.sizeBytes > MAX_ATTACHMENT_BYTES) {
            _state.update { it.copy(errorMessage = "File exceeds 25 MB limit") }
            return
        }

        val localId = generateLocalId()
        val entry = PendingAttachment(
            localId = localId,
            sessionId = session.id,
            filename = picked.filename,
            mimeType = picked.mimeType,
            sizeBytes = picked.sizeBytes,
            previewBytes = picked.previewBytes,
            isUploading = true,
        )
        _state.update { it.copy(pendingAttachments = it.pendingAttachments + entry, errorMessage = null) }

        scope.launch {
            try {
                val bytes = picked.readBytes()
                if (bytes.size.toLong() > MAX_ATTACHMENT_BYTES) {
                    throw IllegalStateException("File exceeds 25 MB limit")
                }
                val uploaded = api.uploadAttachment(
                    sessionId = session.id,
                    filename = picked.filename,
                    mimeType = picked.mimeType,
                    bytes = bytes,
                )
                _state.update { st ->
                    val nextThumbs = if (picked.previewBytes != null) {
                        st.attachmentThumbnails + (uploaded.id to picked.previewBytes)
                    } else {
                        st.attachmentThumbnails
                    }
                    st.copy(
                        pendingAttachments = st.pendingAttachments.map { item ->
                            if (item.localId == localId) {
                                item.copy(
                                    filename = uploaded.filename,
                                    sizeBytes = uploaded.sizeBytes,
                                    uploaded = uploaded,
                                    isUploading = false,
                                    error = null,
                                )
                            } else {
                                item
                            }
                        },
                        attachmentThumbnails = nextThumbs,
                    )
                }
            } catch (e: Throwable) {
                val msg = friendlyError(e)
                _state.update { st ->
                    st.copy(
                        pendingAttachments = st.pendingAttachments.map { item ->
                            if (item.localId == localId) {
                                item.copy(isUploading = false, error = msg)
                            } else {
                                item
                            }
                        },
                        errorMessage = "Upload failed: $msg",
                    )
                }
            }
        }
    }

    fun removePendingAttachment(localId: String) {
        _state.update { st ->
            st.copy(pendingAttachments = st.pendingAttachments.filterNot { it.localId == localId })
        }
    }

    fun loadAttachmentThumbnail(sessionId: String, attachment: AttachmentRecord) {
        if (!attachment.mimeType.startsWith("image/")) return
        if (_state.value.attachmentThumbnails.containsKey(attachment.id)) return
        if (attachment.sizeBytes > 12L * 1024L * 1024L) return
        scope.launch {
            val shouldFetch = thumbnailMutex.withLock {
                if (_state.value.attachmentThumbnails.containsKey(attachment.id)) {
                    false
                } else {
                    inFlightThumbnails.add(attachment.id)
                }
            }
            if (!shouldFetch) return@launch
            try {
                val bytes = api.downloadAttachmentBytes(sessionId, attachment.id)
                _state.update { st ->
                    st.copy(attachmentThumbnails = st.attachmentThumbnails + (attachment.id to bytes))
                }
            } catch (_: Throwable) {
                // Keep placeholder file chip if thumbnail download fails.
            } finally {
                thumbnailMutex.withLock {
                    inFlightThumbnails.remove(attachment.id)
                }
            }
        }
    }

    fun sendMessage(prompt: String) {
        val session = _state.value.selectedSession ?: return
        val pending = _state.value.pendingAttachments
        if (pending.any { it.isUploading }) {
            _state.update { it.copy(infoMessage = "Please wait for uploads to finish") }
            return
        }
        val ready = pending.mapNotNull { it.uploaded }
        val clean = prompt.trim()
        if (clean.isEmpty() && ready.isEmpty()) return

        scope.launch {
            _state.update { it.copy(isSending = true, errorMessage = null) }
            try {
                val started = api.postMessage(
                    session.id,
                    PostMessageRequest(
                        prompt = clean,
                        attachmentIds = ready.map { it.id },
                        model = session.model,
                        mode = session.mode,
                        effort = session.effort,
                        sandbox = session.sandbox,
                    ),
                )
                _state.update { st ->
                    val appended = if (st.messages.any { it.id == started.userMessage.id }) {
                        st.messages
                    } else {
                        st.messages + started.userMessage
                    }
                    st.copy(
                        isSending = false,
                        messages = appended,
                        pendingAttachments = emptyList(),
                        activeRunId = started.run.id,
                        activeRunSessionId = started.sessionId,
                        streaming = StreamingMessage(
                            sessionId = started.sessionId,
                            runId = started.run.id,
                            status = "running",
                        ),
                    )
                }
                refreshSessionsQuietly()
            } catch (e: Throwable) {
                _state.update { it.copy(isSending = false, errorMessage = friendlyError(e)) }
            }
        }
    }

    fun cancelActiveRun() {
        val runId = _state.value.activeRunId ?: return
        scope.launch {
            runCatching { api.cancelRun(runId) }
                .onFailure { e -> _state.update { it.copy(errorMessage = friendlyError(e)) } }
        }
    }

    private fun bootstrapAfterAuth() {
        scope.launch {
            loadCoreData()
            val sid = _state.value.selectedSessionId
            if (sid != null) {
                loadMessages(sid)
            }
        }
        startWebSocket()
    }

    private suspend fun loadCoreData() {
        _state.update { it.copy(isLoading = true) }
        try {
            val status = api.authStatus()
            val settings = api.getSettings()
            val ws = api.listWorkspaces()
            val sessions = api.listSessions()
            val selected = _state.value.selectedSessionId?.takeIf { id ->
                sessions.any { it.id == id }
            } ?: sessions.firstOrNull()?.id

            val activeSession = sessions.firstOrNull { it.activeRunId != null }

            _state.update {
                it.copy(
                    authStatus = status,
                    serverSettings = settings,
                    workspaces = ws.workspaces,
                    workspaceRoot = ws.root,
                    sessions = sessions,
                    selectedSessionId = selected,
                    activeRunId = activeSession?.activeRunId ?: it.activeRunId,
                    activeRunSessionId = activeSession?.id ?: it.activeRunSessionId,
                    isLoading = false,
                )
            }

            // Load secondary metadata in background without blocking initial UI.
            scope.launch {
                runCatching { api.fetchModels() }
                    .onSuccess { res ->
                        _state.update { it.copy(models = res.models, modelFamilies = res.families) }
                    }
                runCatching { api.listUsage() }
                    .onSuccess { list -> _state.update { it.copy(usage = list) } }
                runCatching { api.listDevices() }
                    .onSuccess { list -> _state.update { it.copy(devices = list) } }
            }
        } catch (e: Throwable) {
            _state.update { it.copy(isLoading = false, errorMessage = friendlyError(e)) }
        }
    }

    private suspend fun loadMessages(sessionId: String) {
        try {
            val msgs = api.listMessages(sessionId)
            _state.update { st ->
                if (st.selectedSessionId == sessionId) {
                    st.copy(messages = msgs)
                } else {
                    st
                }
            }
        } catch (e: Throwable) {
            _state.update { it.copy(errorMessage = friendlyError(e)) }
        }
    }

    private suspend fun refreshSessionsQuietly() {
        runCatching { api.listSessions() }
            .onSuccess { list -> _state.update { it.copy(sessions = list) } }
    }

    private fun startWebSocket() {
        wsJob?.cancel()
        wsJob = scope.launch {
            api.streamEvents { connState ->
                _state.update { it.copy(connectionState = connState) }
            }.collect { event ->
                handleWsEvent(event)
            }
        }
    }

    private fun handleWsEvent(ev: WsEventEnvelope) {
        when (ev.event) {
            "auth.ok" -> {
                val activeId = ev.data["active_run_id"]?.jsonPrimitive?.contentOrNull
                _state.update { it.copy(activeRunId = activeId) }
                refreshSessionsInBackground()
            }

            "session.updated" -> {
                val sid = ev.sessionId ?: return
                val convId = ev.data["conversation_id"]?.jsonPrimitive?.contentOrNull
                if (convId != null) {
                    _state.update { st ->
                        st.copy(
                            sessions = st.sessions.map {
                                if (it.id == sid) it.copy(conversationId = convId) else it
                            }
                        )
                    }
                }
            }

            "run.status" -> {
                val status = ev.data["status"]?.jsonPrimitive?.contentOrNull ?: return
                val sid = ev.sessionId
                val rid = ev.runId
                if (status == "running") {
                    _state.update { st ->
                        st.copy(
                            activeRunId = rid,
                            activeRunSessionId = sid,
                            streaming = if (rid != null && sid != null) {
                                if (st.streaming?.runId == rid) st.streaming
                                else StreamingMessage(sessionId = sid, runId = rid, status = status)
                            } else {
                                st.streaming
                            },
                        )
                    }
                } else {
                    val err = ev.data["error"]?.jsonPrimitive?.contentOrNull
                    _state.update { st ->
                        st.copy(
                            activeRunId = if (st.activeRunId == rid) null else st.activeRunId,
                            activeRunSessionId = if (st.activeRunId == rid) null else st.activeRunSessionId,
                            streaming = if (st.streaming?.runId == rid) null else st.streaming,
                            errorMessage = if (status == "failed" && err != null) err else st.errorMessage,
                        )
                    }
                    scope.launch {
                        refreshSessionsQuietly()
                        if (sid != null && sid == _state.value.selectedSessionId) {
                            loadMessages(sid)
                        }
                    }
                    refreshUsageQuietly()
                }
            }

            "message.delta" -> {
                val delta = ev.data["text"]?.jsonPrimitive?.contentOrNull ?: return
                val stepIndex = ev.data["step_index"]?.jsonPrimitive?.longOrNull
                val sid = ev.sessionId ?: return
                val rid = ev.runId ?: return
                _state.update { st ->
                    val current = st.streaming?.takeIf { it.runId == rid }
                        ?: StreamingMessage(sessionId = sid, runId = rid, stepIndex = stepIndex)
                    val needsBreak = current.stepIndex != null &&
                        stepIndex != null &&
                        current.stepIndex != stepIndex &&
                        current.text.isNotEmpty() &&
                        !current.text.endsWith("\n\n")
                    val nextText = if (needsBreak) "${current.text}\n\n$delta" else current.text + delta
                    st.copy(
                        streaming = current.copy(
                            stepIndex = stepIndex ?: current.stepIndex,
                            text = nextText,
                        )
                    )
                }
            }

            "message.committed" -> {
                val sid = ev.sessionId ?: return
                val rid = ev.runId ?: return
                val msgElement = ev.data["message"] ?: return
                val committed = runCatching {
                    wsJson.decodeFromJsonElement<MessageRecord>(msgElement)
                }.getOrNull() ?: return
                _state.update { st ->
                    val nextMessages = if (st.selectedSessionId == sid && st.messages.none { it.id == committed.id }) {
                        st.messages + committed
                    } else {
                        st.messages
                    }
                    val nextStreaming = if (st.streaming?.runId == rid) {
                        StreamingMessage(sessionId = sid, runId = rid, status = "running")
                    } else {
                        st.streaming
                    }
                    st.copy(messages = nextMessages, streaming = nextStreaming)
                }
            }

            "tool.start" -> {
                val sid = ev.sessionId ?: return
                val rid = ev.runId ?: return
                val tool = ToolEventData(
                    stepIndex = ev.data["step_index"]?.jsonPrimitive?.longOrNull,
                    toolName = ev.data["tool_name"]?.jsonPrimitive?.contentOrNull ?: "tool",
                    state = "ACTIVE",
                    parameters = ev.data["parameters"],
                )
                _state.update { st ->
                    val current = st.streaming?.takeIf { it.runId == rid }
                        ?: StreamingMessage(sessionId = sid, runId = rid)
                    st.copy(streaming = current.copy(tools = current.tools + tool))
                }
            }

            "tool.output" -> {
                val sid = ev.sessionId ?: return
                val rid = ev.runId ?: return
                val stepIndex = ev.data["step_index"]?.jsonPrimitive?.longOrNull
                val finishedTool = ToolEventData(
                    stepIndex = stepIndex,
                    toolName = ev.data["tool_name"]?.jsonPrimitive?.contentOrNull ?: "tool",
                    state = ev.data["state"]?.jsonPrimitive?.contentOrNull ?: "DONE",
                    durationSeconds = ev.data["duration_seconds"]?.jsonPrimitive?.doubleOrNull,
                    parameters = ev.data["parameters"],
                    output = ev.data["output"],
                    error = ev.data["error"],
                )
                _state.update { st ->
                    val current = st.streaming?.takeIf { it.runId == rid }
                        ?: StreamingMessage(sessionId = sid, runId = rid)
                    val idx = if (stepIndex != null) {
                        current.tools.indexOfLast { it.stepIndex == stepIndex }
                    } else {
                        -1
                    }
                    val updatedTools = if (idx >= 0) {
                        current.tools.toMutableList().apply { set(idx, finishedTool) }
                    } else {
                        current.tools + finishedTool
                    }
                    st.copy(streaming = current.copy(tools = updatedTools))
                }
            }

            "error" -> {
                val msg = ev.data["message"]?.jsonPrimitive?.contentOrNull
                if (!msg.isNullOrBlank()) {
                    _state.update { it.copy(errorMessage = msg) }
                }
            }

            "result" -> {
                // Messages reload happens on run.status completion; parse denied_actions notice if present.
                val denied = ev.data["denied_actions"]
                if (denied is JsonArray && denied.isNotEmpty()) {
                    val names = denied.mapNotNull {
                        runCatching {
                            val obj = it.jsonObject
                            obj["display_name"]?.jsonPrimitive?.contentOrNull
                                ?: obj["action"]?.jsonPrimitive?.contentOrNull
                        }.getOrNull()
                    }.filter { it.isNotBlank() }
                    if (names.isNotEmpty()) {
                        _state.update {
                            it.copy(infoMessage = "Blocked by mode/sandbox: ${names.joinToString(", ")}")
                        }
                    }
                }
            }
        }
    }

    private fun refreshSessionsInBackground() {
        scope.launch {
            refreshSessionsQuietly()
            val sid = _state.value.selectedSessionId
            if (sid != null) {
                loadMessages(sid)
            }
        }
    }

    private fun handleSessionExpired() {
        wsJob?.cancel()
        wsJob = null
        _state.value = AppUiState(
            initialized = true,
            credentials = null,
            errorMessage = "Session expired or revoked. Please pair this device again.",
        )
    }

    private fun friendlyError(e: Throwable): String = when (e) {
        is ApiException -> e.message
        else -> e.message ?: e::class.simpleName ?: "Unexpected error"
    }
}

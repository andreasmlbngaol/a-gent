package id.andreasmlbngaol.agent.data.storage

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private const val STORAGE_KEY = "agent_session_credentials"

@OptIn(ExperimentalWasmJsInterop::class)
private fun jsCredGet(key: String): String? =
    js("(() => { try { return globalThis.localStorage.getItem(key); } catch (e) { return null; } })()")

@OptIn(ExperimentalWasmJsInterop::class)
private fun jsCredSet(key: String, value: String): Unit =
    js("(() => { try { globalThis.localStorage.setItem(key, value); } catch (e) {} })()")

@OptIn(ExperimentalWasmJsInterop::class)
private fun jsCredRemove(key: String): Unit =
    js("(() => { try { globalThis.localStorage.removeItem(key); } catch (e) {} })()")

private class WasmJsSecureStore : SecureStore {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = false }

    override fun load(): StoredSessionCredentials? {
        val raw = jsCredGet(STORAGE_KEY) ?: return null
        return runCatching {
            json.decodeFromString<StoredSessionCredentials>(raw)
        }.getOrNull()
    }

    override fun save(credentials: StoredSessionCredentials) {
        jsCredSet(STORAGE_KEY, json.encodeToString(credentials))
    }

    override fun clear() {
        jsCredRemove(STORAGE_KEY)
    }
}

actual fun createSecureStore(): SecureStore = WasmJsSecureStore()

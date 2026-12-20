package id.andreasmlbngaol.agent.data.storage

import kotlinx.serialization.Serializable

@Serializable
data class StoredSessionCredentials(
    val serverUrl: String,
    val deviceId: String,
    val deviceName: String,
    val accessToken: String,
    val accessExpiresAt: String,
    val refreshToken: String,
    val refreshExpiresAt: String,
)

interface SecureStore {
    fun load(): StoredSessionCredentials?
    fun save(credentials: StoredSessionCredentials)
    fun clear()
}

expect fun createSecureStore(): SecureStore

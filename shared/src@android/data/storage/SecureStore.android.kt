package id.andreasmlbngaol.agent.data.storage

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val PREFS_NAME = "agent_secure_store"
private const val KEY_BLOB = "credentials_gcm"
private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
private const val KEY_ALIAS = "agent_remote_credentials_key"
private const val TRANSFORMATION = "AES/GCM/NoPadding"

private var cachedAppContext: Context? = null

fun initAndroidSecureStore(context: Context) {
    cachedAppContext = context.applicationContext
}

private class AndroidSecureStore(private val context: Context) : SecureStore {
    private val json = Json { ignoreUnknownKeys = true }
    private val prefs get() = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): StoredSessionCredentials? {
        val raw = prefs.getString(KEY_BLOB, null) ?: return null
        return runCatching {
            val parts = raw.split(':', limit = 2)
            if (parts.size != 2) return null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val cipherText = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            val plain = cipher.doFinal(cipherText).decodeToString()
            json.decodeFromString<StoredSessionCredentials>(plain)
        }.getOrNull()
    }

    override fun save(credentials: StoredSessionCredentials) {
        val plainBytes = json.encodeToString(credentials).encodeToByteArray()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val ivB64 = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val ctB64 = Base64.encodeToString(cipher.doFinal(plainBytes), Base64.NO_WRAP)
        prefs.edit().putString(KEY_BLOB, "$ivB64:$ctB64").apply()
    }

    override fun clear() {
        prefs.edit().remove(KEY_BLOB).apply()
    }

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        gen.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }
}

actual fun createSecureStore(): SecureStore {
    val ctx = checkNotNull(cachedAppContext) {
        "initAndroidSecureStore(applicationContext) must be called before createSecureStore()"
    }
    return AndroidSecureStore(ctx)
}

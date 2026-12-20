package id.andreasmlbngaol.agent.data.storage

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.attribute.PosixFilePermissions

private class JvmSecureStore : SecureStore {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = false }
    private val filePath: Path by lazy {
        val base = System.getenv("XDG_CONFIG_HOME")
            ?.takeIf { it.isNotBlank() }
            ?.let { Paths.get(it) }
            ?: Paths.get(System.getProperty("user.home"), ".config")
        base.resolve("antigravity-remote").resolve("credentials.json")
    }

    override fun load(): StoredSessionCredentials? {
        if (!Files.exists(filePath)) return null
        return runCatching {
            val content = Files.readString(filePath)
            json.decodeFromString<StoredSessionCredentials>(content)
        }.getOrNull()
    }

    override fun save(credentials: StoredSessionCredentials) {
        val parent = filePath.parent
        Files.createDirectories(parent)
        trySetPerms(parent, "rwx------")
        val tmp = parent.resolve("credentials.json.tmp")
        Files.writeString(tmp, json.encodeToString(credentials))
        trySetPerms(tmp, "rw-------")
        Files.move(
            tmp,
            filePath,
            java.nio.file.StandardCopyOption.REPLACE_EXISTING,
            java.nio.file.StandardCopyOption.ATOMIC_MOVE,
        )
        trySetPerms(filePath, "rw-------")
    }

    override fun clear() {
        try {
            Files.deleteIfExists(filePath)
        } catch (_: Throwable) {
            // Ignore missing/unreadable credential file on logout.
        }
    }

    private fun trySetPerms(path: Path, perms: String) {
        try {
            Files.setPosixFilePermissions(path, PosixFilePermissions.fromString(perms))
        } catch (_: UnsupportedOperationException) {
            // Non-POSIX filesystem.
        }
    }
}

actual fun createSecureStore(): SecureStore = JvmSecureStore()

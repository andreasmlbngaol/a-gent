package id.andreasmlbngaol.agent

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.ktor.client.HttpClient
import kotlinx.serialization.json.Json

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform

expect fun currentEpochSeconds(): Long

expect fun generateLocalId(): String

expect fun createPlatformHttpClient(json: Json): HttpClient

expect fun loadThemeModePreference(): String?

expect fun saveThemeModePreference(value: String)

expect fun loadFontScalePreference(): String?

expect fun saveFontScalePreference(value: String)

@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)

@Composable
expect fun PlatformLazyVerticalScrollbar(listState: LazyListState, modifier: Modifier = Modifier)

@Composable
expect fun PlatformVerticalScrollbar(scrollState: ScrollState, modifier: Modifier = Modifier)

private const val HEX_CHARS = "0123456789ABCDEF"

/**
 * Pure multiplatform UTF-8 percent-encoder (RFC 3986 unreserved characters kept literal).
 */
fun percentEncodeUtf8(value: String): String {
    val bytes = value.encodeToByteArray()
    val sb = StringBuilder(bytes.size)
    for (b in bytes) {
        val v = b.toInt() and 0xFF
        val isUnreserved =
            v in 'A'.code..'Z'.code ||
                v in 'a'.code..'z'.code ||
                v in '0'.code..'9'.code ||
                v == '-'.code || v == '_'.code || v == '.'.code || v == '~'.code
        if (isUnreserved) {
            sb.append(v.toChar())
        } else {
            sb.append('%')
            sb.append(HEX_CHARS[v ushr 4])
            sb.append(HEX_CHARS[v and 0x0F])
        }
    }
    return sb.toString()
}

/**
 * Pure multiplatform UTF-8 percent-decoder. Invalid escape sequences are preserved literally.
 */
fun percentDecodeUtf8(value: String): String {
    if ('%' !in value) return value
    val out = ArrayList<Byte>(value.length)
    var i = 0
    while (i < value.length) {
        val c = value[i]
        if (c == '%' && i + 2 < value.length) {
            val hi = hexVal(value[i + 1])
            val lo = hexVal(value[i + 2])
            if (hi >= 0 && lo >= 0) {
                out.add(((hi shl 4) or lo).toByte())
                i += 3
                continue
            }
        }
        val encoded = c.toString().encodeToByteArray()
        for (b in encoded) out.add(b)
        i++
    }
    return out.toByteArray().decodeToString()
}

private fun hexVal(c: Char): Int = when (c) {
    in '0'..'9' -> c - '0'
    in 'A'..'F' -> c - 'A' + 10
    in 'a'..'f' -> c - 'a' + 10
    else -> -1
}

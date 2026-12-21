package id.andreasmlbngaol.agent

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import kotlin.math.roundToInt

data class PickedAttachment(
    val filename: String,
    val mimeType: String,
    val sizeBytes: Long,
    val readBytes: suspend () -> ByteArray,
    val previewBytes: ByteArray? = null,
)

interface AttachmentPicker {
    val supportsCamera: Boolean
    fun pickImage()
    fun pickFile()
    fun capturePhoto()
}

@Composable
expect fun rememberAttachmentPicker(
    onPicked: (PickedAttachment) -> Unit,
    onError: (String) -> Unit,
): AttachmentPicker

@Composable
expect fun decodeImageBitmap(bytes: ByteArray): ImageBitmap?

fun formatFileSize(bytes: Long): String = when {
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "${(bytes / 1024.0).roundToInt().coerceAtLeast(1)} KB"
    else -> {
        val mb = (bytes * 10 / (1024L * 1024L)) / 10.0
        "$mb MB"
    }
}

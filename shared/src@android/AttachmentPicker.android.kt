package id.andreasmlbngaol.agent

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

private const val MAX_DIRECT_IMAGE_BYTES = 4L * 1024L * 1024L
private const val MAX_IMAGE_DIM_PX = 2048
private const val MAX_THUMB_DIM_PX = 180

@Composable
actual fun rememberAttachmentPicker(
    onPicked: (PickedAttachment) -> Unit,
    onError: (String) -> Unit,
): AttachmentPicker {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latestOnPicked by rememberUpdatedState(onPicked)
    val latestOnError by rememberUpdatedState(onError)
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    fun handleUri(uri: Uri, fallbackName: String, fallbackMime: String) {
        scope.launch {
            try {
                val picked = withContext(Dispatchers.IO) {
                    buildPickedFromUri(context, uri, fallbackName, fallbackMime)
                }
                latestOnPicked(picked)
            } catch (e: Throwable) {
                latestOnError(e.message ?: "Failed to read selected file")
            }
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            handleUri(uri, "image.jpg", "image/jpeg")
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            handleUri(uri, "file.bin", "application/octet-stream")
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val uri = pendingCameraUri
        val file = pendingCameraFile
        pendingCameraUri = null
        pendingCameraFile = null
        if (success && uri != null && file != null && file.exists() && file.length() > 0L) {
            handleUri(uri, file.name, "image/jpeg")
        } else {
            file?.delete()
        }
    }

    return remember(context) {
        object : AttachmentPicker {
            override val supportsCamera: Boolean = true

            override fun pickImage() {
                try {
                    imagePicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                } catch (e: Throwable) {
                    latestOnError(e.message ?: "Could not open image picker")
                }
            }

            override fun pickFile() {
                try {
                    filePicker.launch(arrayOf("*/*"))
                } catch (e: Throwable) {
                    latestOnError(e.message ?: "Could not open file picker")
                }
            }

            override fun capturePhoto() {
                try {
                    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
                    val file = File(dir, "photo-${System.currentTimeMillis()}.jpg")
                    val uri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        file,
                    )
                    pendingCameraFile = file
                    pendingCameraUri = uri
                    cameraLauncher.launch(uri)
                } catch (e: Throwable) {
                    latestOnError(e.message ?: "Could not open camera")
                }
            }
        }
    }
}

private fun buildPickedFromUri(
    context: Context,
    uri: Uri,
    fallbackName: String,
    fallbackMime: String,
): PickedAttachment {
    val resolver = context.contentResolver
    var displayName = fallbackName
    var sizeBytes = -1L
    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
        ?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                    displayName = cursor.getString(nameIdx).ifBlank { fallbackName }
                }
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                    sizeBytes = cursor.getLong(sizeIdx)
                }
            }
        }
    val mimeType = resolver.getType(uri)?.takeIf { it.isNotBlank() } ?: fallbackMime
    val isImage = mimeType.startsWith("image/")

    val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
        ?: throw IllegalStateException("Cannot open selected file")
    val actualSize = if (rawBytes.isNotEmpty()) rawBytes.size.toLong() else sizeBytes.coerceAtLeast(0L)

    // Compress oversized camera/gallery photos to keep uploads fast and VPS disk lean.
    val (finalBytes, finalMime, finalName) = if (isImage && actualSize > MAX_DIRECT_IMAGE_BYTES) {
        val compressed = downscaleImageToJpeg(rawBytes, MAX_IMAGE_DIM_PX, 86)
        if (compressed != null && compressed.size < rawBytes.size) {
            val stem = displayName.substringBeforeLast('.', displayName)
            Triple(compressed, "image/jpeg", "$stem.jpg")
        } else {
            Triple(rawBytes, mimeType, displayName)
        }
    } else {
        Triple(rawBytes, mimeType, displayName)
    }

    val preview = if (isImage) downscaleImageToJpeg(finalBytes, MAX_THUMB_DIM_PX, 75) else null
    return PickedAttachment(
        filename = finalName,
        mimeType = finalMime,
        sizeBytes = finalBytes.size.toLong(),
        readBytes = { finalBytes },
        previewBytes = preview,
    )
}

private fun downscaleImageToJpeg(bytes: ByteArray, maxDim: Int, quality: Int): ByteArray? = try {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
        null
    } else {
        var sample = 1
        while (bounds.outWidth / sample > maxDim * 2 || bounds.outHeight / sample > maxDim * 2) {
            sample *= 2
        }
        val decoded = BitmapFactory.decodeByteArray(
            bytes,
            0,
            bytes.size,
            BitmapFactory.Options().apply { inSampleSize = sample },
        ) ?: return null
        val largest = maxOf(decoded.width, decoded.height)
        val scaled = if (largest > maxDim) {
            val ratio = maxDim.toFloat() / largest.toFloat()
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * ratio).toInt().coerceAtLeast(1),
                (decoded.height * ratio).toInt().coerceAtLeast(1),
                true,
            )
        } else {
            decoded
        }
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        if (scaled !== decoded) scaled.recycle()
        decoded.recycle()
        out.toByteArray()
    }
} catch (_: Throwable) {
    null
}

@Composable
actual fun decodeImageBitmap(bytes: ByteArray): ImageBitmap? = remember(bytes) {
    try {
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    } catch (_: Throwable) {
        null
    }
}

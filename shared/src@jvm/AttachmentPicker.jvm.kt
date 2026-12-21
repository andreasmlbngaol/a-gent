package id.andreasmlbngaol.agent

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.github.eduramiba.webcamcapture.drivers.NativeDriver
import com.github.sarxos.webcam.WebcamDevice
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image as SkiaImage
import java.awt.Dimension
import java.awt.FileDialog
import java.awt.Frame
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam
import javax.imageio.stream.MemoryCacheImageOutputStream
import javax.swing.SwingUtilities

private val IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp")

/**
 * Talks directly to [NativeDriver] with scanning disabled, bypassing sarxos Webcam
 * whose background discovery daemon polls busy V4L2 devices and spuriously calls dispose().
 * All open/grab/close calls execute serially on one dedicated daemon thread so close()
 * never races with open()/getImage() or gets aborted by coroutine cancellation.
 */
private object DesktopCameraBackend {
    private val driver by lazy { NativeDriver(false) }
    val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "agent-desktop-camera").apply { isDaemon = true }
    }

    fun listDevices(): List<WebcamDevice> = driver.devices
}

@Composable
actual fun rememberAttachmentPicker(
    onPicked: (PickedAttachment) -> Unit,
    onError: (String) -> Unit,
): AttachmentPicker {
    val scope = rememberCoroutineScope()
    val latestOnPicked by rememberUpdatedState(onPicked)
    val latestOnError by rememberUpdatedState(onError)
    var cameraDialogOpen by remember { mutableStateOf(false) }

    fun openDialog(imagesOnly: Boolean) {
        SwingUtilities.invokeLater {
            try {
                val dialog = FileDialog(
                    null as Frame?,
                    if (imagesOnly) "Select Image" else "Select File",
                    FileDialog.LOAD,
                )
                if (imagesOnly) {
                    dialog.setFilenameFilter { _, name ->
                        val ext = name.substringAfterLast('.', "").lowercase()
                        ext in IMAGE_EXTENSIONS
                    }
                }
                dialog.isVisible = true
                val dir = dialog.directory
                val fileName = dialog.file
                if (dir != null && fileName != null) {
                    val file = File(dir, fileName)
                    scope.launch {
                        try {
                            val picked = withContext(Dispatchers.IO) {
                                buildPickedFromFile(file)
                            }
                            latestOnPicked(picked)
                        } catch (e: Throwable) {
                            latestOnError(e.message ?: "Failed to read selected file")
                        }
                    }
                }
            } catch (e: Throwable) {
                latestOnError(e.message ?: "Could not open file chooser")
            }
        }
    }

    if (cameraDialogOpen) {
        DesktopCameraDialog(
            onCaptured = { picked ->
                cameraDialogOpen = false
                latestOnPicked(picked)
            },
            onDismiss = { cameraDialogOpen = false },
            onError = { message ->
                cameraDialogOpen = false
                latestOnError(message)
            },
        )
    }

    return remember {
        object : AttachmentPicker {
            override val supportsCamera: Boolean = true
            override fun pickImage() = openDialog(imagesOnly = true)
            override fun pickFile() = openDialog(imagesOnly = false)
            override fun capturePhoto() {
                cameraDialogOpen = true
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DesktopCameraDialog(
    onCaptured: (PickedAttachment) -> Unit,
    onDismiss: () -> Unit,
    onError: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val latestOnCaptured by rememberUpdatedState(onCaptured)
    val latestOnError by rememberUpdatedState(onError)

    var devices by remember { mutableStateOf<List<WebcamDevice>>(emptyList()) }
    var selectedIndex by remember { mutableStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var isCapturing by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var previewBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var cameraMenuOpen by remember { mutableStateOf(false) }

    val pendingCaptureRef = remember { AtomicReference<CompletableDeferred<BufferedImage?>?>(null) }

    // Enumerate camera devices once per dialog open (never polled while streaming).
    DisposableEffect(Unit) {
        val active = AtomicBoolean(true)
        DesktopCameraBackend.executor.execute {
            if (!active.get()) return@execute
            try {
                val found = DesktopCameraBackend.listDevices()
                SwingUtilities.invokeLater {
                    if (!active.get()) return@invokeLater
                    if (found.isEmpty()) {
                        latestOnError("No camera found on this device")
                    } else {
                        devices = found
                        selectedIndex = 0
                    }
                }
            } catch (e: Throwable) {
                SwingUtilities.invokeLater {
                    if (active.get()) {
                        latestOnError(e.message ?: "Failed to initialize camera")
                    }
                }
            }
        }
        onDispose { active.set(false) }
    }

    val activeDevice = devices.getOrNull(selectedIndex)

    DisposableEffect(activeDevice) {
        val device = activeDevice ?: return@DisposableEffect onDispose { }
        val localStop = AtomicBoolean(false)
        isLoading = true
        cameraError = null
        previewBitmap = null

        DesktopCameraBackend.executor.execute {
            var opened = false
            try {
                val orderedSizes = orderedResolutions(device.resolutions)
                for (candidate in orderedSizes) {
                    if (localStop.get()) return@execute
                    device.resolution = candidate
                    device.open()
                    if (device.isOpen) {
                        opened = true
                        break
                    }
                }
                if (!opened && orderedSizes.isEmpty() && !localStop.get()) {
                    device.open()
                    opened = device.isOpen
                }
                if (!opened) {
                    SwingUtilities.invokeLater {
                        if (!localStop.get()) {
                            cameraError = "Could not open ${device.name}. It may be in use by another app."
                            isLoading = false
                        }
                    }
                    return@execute
                }

                var reportedReady = false
                while (!localStop.get()) {
                    val frame = device.image
                    if (frame != null) {
                        // Snapshot into a fresh RGB BufferedImage because NokhwaVideoDevice reuses one instance.
                        val snapshot = copyToRgb(frame)
                        pendingCaptureRef.getAndSet(null)?.complete(snapshot)
                        val bitmap = snapshot.toComposeImageBitmap()
                        SwingUtilities.invokeLater {
                            if (!localStop.get()) {
                                previewBitmap = bitmap
                                if (!reportedReady) {
                                    reportedReady = true
                                    isLoading = false
                                }
                            }
                        }
                    }
                    Thread.sleep(33L)
                }
            } catch (_: InterruptedException) {
                // Exiting cleanly via dispose.
            } catch (e: Throwable) {
                pendingCaptureRef.getAndSet(null)?.completeExceptionally(e)
                SwingUtilities.invokeLater {
                    if (!localStop.get()) {
                        cameraError = e.message ?: "Camera stream error"
                        isLoading = false
                    }
                }
            } finally {
                pendingCaptureRef.getAndSet(null)?.complete(null)
                if (opened || device.isOpen) {
                    try {
                        device.close()
                    } catch (_: Throwable) {
                        // Ignore driver shutdown errors while tearing down.
                    }
                }
            }
        }

        onDispose {
            localStop.set(true)
        }
    }

    Dialog(
        onDismissRequest = { if (!isCapturing) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .widthIn(min = 420.dp, max = 720.dp)
                .fillMaxWidth(0.9f),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Camera",
                            style = MaterialTheme.typography.headlineSmallEmphasized,
                        )
                        activeDevice?.let { dev ->
                            Text(
                                text = dev.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (devices.size > 1) {
                        Box {
                            FilledTonalIconButton(
                                onClick = { cameraMenuOpen = true },
                                shapes = IconButtonDefaults.shapes(),
                                enabled = !isCapturing,
                            ) {
                                Icon(Icons.Rounded.Cameraswitch, contentDescription = "Switch camera")
                            }
                            DropdownMenu(
                                expanded = cameraMenuOpen,
                                onDismissRequest = { cameraMenuOpen = false },
                                shape = MaterialTheme.shapes.large,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            ) {
                                devices.forEachIndexed { idx, dev ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = dev.name,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                        onClick = {
                                            cameraMenuOpen = false
                                            selectedIndex = idx
                                        },
                                    )
                                }
                            }
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        shapes = IconButtonDefaults.shapes(),
                        enabled = !isCapturing,
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close camera")
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                    contentAlignment = Alignment.Center,
                ) {
                    val bmp = previewBitmap
                    when {
                        cameraError != null -> Text(
                            text = cameraError.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(20.dp),
                        )
                        bmp != null -> Image(
                            bitmap = bmp,
                            contentDescription = "Camera preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                        isLoading -> Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            LoadingIndicator(modifier = Modifier.size(36.dp))
                            Text(
                                text = "Starting camera…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = onDismiss,
                        shapes = ButtonDefaults.shapes(),
                        enabled = !isCapturing,
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            isCapturing = true
                            val deferred = CompletableDeferred<BufferedImage?>()
                            pendingCaptureRef.set(deferred)
                            scope.launch {
                                try {
                                    val snapshot = deferred.await()
                                    if (snapshot == null) {
                                        isCapturing = false
                                        latestOnError("Failed to capture frame from camera")
                                        return@launch
                                    }
                                    val picked = withContext(Dispatchers.IO) {
                                        buildPickedFromRgbImage(snapshot)
                                    }
                                    latestOnCaptured(picked)
                                } catch (e: Throwable) {
                                    isCapturing = false
                                    latestOnError(e.message ?: "Failed to capture photo")
                                }
                            }
                        },
                        shapes = ButtonDefaults.shapes(),
                        enabled = !isCapturing && previewBitmap != null && cameraError == null,
                    ) {
                        if (isCapturing) {
                            LoadingIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Icon(
                                Icons.Rounded.PhotoCamera,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text("Capture")
                    }
                }
            }
        }
    }
}

private fun orderedResolutions(sizes: Array<Dimension>?): List<Dimension> {
    if (sizes.isNullOrEmpty()) return emptyList()
    val preferred = sizes
        .filter { it.width <= 1280 && it.height <= 720 }
        .sortedByDescending { it.width * it.height }
    val rest = sizes
        .filter { it.width > 1280 || it.height > 720 }
        .sortedBy { it.width * it.height }
    return preferred + rest
}

private fun copyToRgb(source: BufferedImage): BufferedImage {
    val target = BufferedImage(source.width, source.height, BufferedImage.TYPE_INT_RGB)
    val g = target.createGraphics()
    g.drawImage(source, 0, 0, null)
    g.dispose()
    return target
}

private fun buildPickedFromRgbImage(rgbImage: BufferedImage): PickedAttachment {
    val jpegBytes = encodeJpeg(rgbImage, quality = 0.90f)
    val preview = createThumbnailPng(jpegBytes, 180)
    val filename = "photo-${System.currentTimeMillis()}.jpg"
    return PickedAttachment(
        filename = filename,
        mimeType = "image/jpeg",
        sizeBytes = jpegBytes.size.toLong(),
        readBytes = { jpegBytes },
        previewBytes = preview,
    )
}

private fun encodeJpeg(image: BufferedImage, quality: Float): ByteArray {
    val out = ByteArrayOutputStream()
    val writers = ImageIO.getImageWritersByFormatName("jpg")
    if (writers.hasNext()) {
        val writer = writers.next()
        try {
            MemoryCacheImageOutputStream(out).use { ios ->
                writer.output = ios
                val param = writer.defaultWriteParam
                if (param.canWriteCompressed()) {
                    param.compressionMode = ImageWriteParam.MODE_EXPLICIT
                    param.compressionQuality = quality.coerceIn(0.1f, 1f)
                }
                writer.write(null, IIOImage(image, null, null), param)
            }
            return out.toByteArray()
        } finally {
            writer.dispose()
        }
    }
    ImageIO.write(image, "jpg", out)
    return out.toByteArray()
}

private fun buildPickedFromFile(file: File): PickedAttachment {
    val bytes = file.readBytes()
    val mimeType = guessMimeType(file)
    val preview = if (mimeType.startsWith("image/")) createThumbnailPng(bytes, 180) else null
    return PickedAttachment(
        filename = file.name,
        mimeType = mimeType,
        sizeBytes = bytes.size.toLong(),
        readBytes = { bytes },
        previewBytes = preview,
    )
}

private fun guessMimeType(file: File): String {
    val probed = try {
        Files.probeContentType(file.toPath())
    } catch (_: Throwable) {
        null
    }
    if (!probed.isNullOrBlank()) return probed
    return when (file.extension.lowercase()) {
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "bmp" -> "image/bmp"
        "pdf" -> "application/pdf"
        "txt", "log" -> "text/plain"
        "md" -> "text/markdown"
        "json" -> "application/json"
        "csv" -> "text/csv"
        "xml" -> "application/xml"
        "zip" -> "application/zip"
        else -> "application/octet-stream"
    }
}

private fun createThumbnailPng(bytes: ByteArray, maxDim: Int): ByteArray? = try {
    val src = ImageIO.read(ByteArrayInputStream(bytes)) ?: return null
    val largest = maxOf(src.width, src.height)
    val ratio = if (largest > maxDim) maxDim.toFloat() / largest.toFloat() else 1f
    val tw = (src.width * ratio).toInt().coerceAtLeast(1)
    val th = (src.height * ratio).toInt().coerceAtLeast(1)
    val outImg = BufferedImage(tw, th, BufferedImage.TYPE_INT_ARGB)
    val g = outImg.createGraphics()
    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
    g.drawImage(src, 0, 0, tw, th, null)
    g.dispose()
    val out = ByteArrayOutputStream()
    ImageIO.write(outImg, "png", out)
    out.toByteArray()
} catch (_: Throwable) {
    null
}

@Composable
actual fun decodeImageBitmap(bytes: ByteArray): ImageBitmap? = remember(bytes) {
    try {
        SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap()
    } catch (_: Throwable) {
        null
    }
}

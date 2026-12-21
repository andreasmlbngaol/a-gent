package id.andreasmlbngaol.agent

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.Image as SkiaImage
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

@OptIn(ExperimentalWasmJsInterop::class)
private fun jsOpenFilePicker(
    accept: String,
    onFile: (name: String, mime: String, size: Double, base64: String, previewBase64: String) -> Unit,
    onError: (String) -> Unit,
): Unit = js(
    """(() => {
        try {
            const input = document.createElement('input');
            input.type = 'file';
            if (accept && accept.length > 0) input.accept = accept;
            input.style.display = 'none';
            const bytesToBase64 = (bytes) => {
                let binary = '';
                const chunk = 0x8000;
                for (let i = 0; i < bytes.length; i += chunk) {
                    const sub = bytes.subarray(i, Math.min(i + chunk, bytes.length));
                    binary += String.fromCharCode.apply(null, sub);
                }
                return btoa(binary);
            };
            const makeThumbBase64 = (file) => new Promise((resolve) => {
                if (!file.type || !file.type.startsWith('image/')) {
                    resolve('');
                    return;
                }
                const url = URL.createObjectURL(file);
                const img = new Image();
                img.onload = () => {
                    try {
                        const maxDim = 180;
                        const scale = Math.min(1, maxDim / Math.max(img.width, img.height, 1));
                        const w = Math.max(1, Math.round(img.width * scale));
                        const h = Math.max(1, Math.round(img.height * scale));
                        const canvas = document.createElement('canvas');
                        canvas.width = w;
                        canvas.height = h;
                        canvas.getContext('2d').drawImage(img, 0, 0, w, h);
                        const dataUrl = canvas.toDataURL('image/png');
                        resolve(dataUrl.split(',')[1] || '');
                    } catch (e) {
                        resolve('');
                    } finally {
                        URL.revokeObjectURL(url);
                    }
                };
                img.onerror = () => {
                    URL.revokeObjectURL(url);
                    resolve('');
                };
                img.src = url;
            });
            input.onchange = async () => {
                try {
                    const file = input.files && input.files[0];
                    if (!file) return;
                    if (file.size > 25 * 1024 * 1024) {
                        onError('File exceeds 25 MB limit');
                        return;
                    }
                    const buffer = await file.arrayBuffer();
                    const b64 = bytesToBase64(new Uint8Array(buffer));
                    const previewB64 = await makeThumbBase64(file);
                    onFile(file.name || 'attachment', file.type || 'application/octet-stream', file.size, b64, previewB64);
                } catch (e) {
                    onError((e && e.message) ? e.message : 'Failed to read selected file');
                } finally {
                    input.remove();
                }
            };
            document.body.appendChild(input);
            input.click();
        } catch (e) {
            onError((e && e.message) ? e.message : 'Could not open file chooser');
        }
    })()""",
)

@OptIn(ExperimentalWasmJsInterop::class)
private fun jsOpenCameraOverlay(
    onCaptured: (name: String, mime: String, size: Double, base64: String, previewBase64: String) -> Unit,
    onError: (String) -> Unit,
): Unit = js(
    """(() => {
        if (!navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) {
            onError('Camera API is not available in this browser (requires HTTPS or localhost)');
            return;
        }
        const backdrop = document.createElement('div');
        backdrop.style.cssText = 'position:fixed;inset:0;z-index:99999;background:rgba(0,0,0,0.68);display:flex;align-items:center;justify-content:center;padding:16px;font-family:system-ui,-apple-system,sans-serif;';
        const card = document.createElement('div');
        card.style.cssText = 'background:#1e1f24;color:#eef0f4;border-radius:28px;padding:20px;width:min(680px,100%);display:flex;flex-direction:column;gap:14px;box-shadow:0 20px 60px rgba(0,0,0,0.45);';
        const header = document.createElement('div');
        header.style.cssText = 'display:flex;align-items:center;justify-content:space-between;font-size:18px;font-weight:600;';
        header.textContent = 'Camera';
        const video = document.createElement('video');
        video.autoplay = true;
        video.playsInline = true;
        video.muted = true;
        video.style.cssText = 'width:100%;aspect-ratio:16/9;background:#0e0f12;border-radius:20px;object-fit:contain;';
        const actions = document.createElement('div');
        actions.style.cssText = 'display:flex;justify-content:flex-end;gap:10px;';
        const cancelBtn = document.createElement('button');
        cancelBtn.textContent = 'Cancel';
        cancelBtn.style.cssText = 'padding:10px 18px;border-radius:999px;border:none;background:transparent;color:#c7c9d4;font-weight:500;cursor:pointer;';
        const captureBtn = document.createElement('button');
        captureBtn.textContent = 'Capture';
        captureBtn.disabled = true;
        captureBtn.style.cssText = 'padding:10px 22px;border-radius:999px;border:none;background:#8ab4f8;color:#0b192f;font-weight:600;cursor:pointer;opacity:0.5;';
        actions.appendChild(cancelBtn);
        actions.appendChild(captureBtn);
        card.appendChild(header);
        card.appendChild(video);
        card.appendChild(actions);
        backdrop.appendChild(card);
        document.body.appendChild(backdrop);

        let stream = null;
        const cleanup = () => {
            if (stream) {
                stream.getTracks().forEach((t) => { try { t.stop(); } catch (e) {} });
                stream = null;
            }
            backdrop.remove();
        };
        const bytesToBase64 = (bytes) => {
            let binary = '';
            const chunk = 0x8000;
            for (let i = 0; i < bytes.length; i += chunk) {
                const sub = bytes.subarray(i, Math.min(i + chunk, bytes.length));
                binary += String.fromCharCode.apply(null, sub);
            }
            return btoa(binary);
        };
        cancelBtn.onclick = cleanup;
        backdrop.onclick = (e) => { if (e.target === backdrop) cleanup(); };

        navigator.mediaDevices.getUserMedia({ video: { width: { ideal: 1280 }, height: { ideal: 720 } }, audio: false })
            .then((s) => {
                stream = s;
                video.srcObject = s;
                captureBtn.disabled = false;
                captureBtn.style.opacity = '1';
            })
            .catch((e) => {
                cleanup();
                onError((e && e.message) ? e.message : 'Camera permission denied or unavailable');
            });

        captureBtn.onclick = () => {
            try {
                const vw = video.videoWidth || 640;
                const vh = video.videoHeight || 480;
                const canvas = document.createElement('canvas');
                canvas.width = vw;
                canvas.height = vh;
                canvas.getContext('2d').drawImage(video, 0, 0, vw, vh);
                const maxDim = 180;
                const scale = Math.min(1, maxDim / Math.max(vw, vh, 1));
                const tCanvas = document.createElement('canvas');
                tCanvas.width = Math.max(1, Math.round(vw * scale));
                tCanvas.height = Math.max(1, Math.round(vh * scale));
                tCanvas.getContext('2d').drawImage(canvas, 0, 0, tCanvas.width, tCanvas.height);
                const previewB64 = tCanvas.toDataURL('image/png').split(',')[1] || '';
                canvas.toBlob(async (blob) => {
                    try {
                        if (!blob) {
                            cleanup();
                            onError('Failed to encode captured photo');
                            return;
                        }
                        const buffer = await blob.arrayBuffer();
                        const b64 = bytesToBase64(new Uint8Array(buffer));
                        cleanup();
                        onCaptured('photo-' + Date.now() + '.jpg', 'image/jpeg', blob.size, b64, previewB64);
                    } catch (err) {
                        cleanup();
                        onError((err && err.message) ? err.message : 'Failed to capture photo');
                    }
                }, 'image/jpeg', 0.9);
            } catch (err) {
                cleanup();
                onError((err && err.message) ? err.message : 'Failed to capture photo');
            }
        };
    })()""",
)

@OptIn(ExperimentalEncodingApi::class)
@Composable
actual fun rememberAttachmentPicker(
    onPicked: (PickedAttachment) -> Unit,
    onError: (String) -> Unit,
): AttachmentPicker {
    val latestOnPicked by rememberUpdatedState(onPicked)
    val latestOnError by rememberUpdatedState(onError)

    val handleResult: (String, String, Double, String, String) -> Unit = { name, mime, size, b64, previewB64 ->
        try {
            val bytes = Base64.decode(b64)
            val preview = previewB64.takeIf { it.isNotEmpty() }?.let { Base64.decode(it) }
            latestOnPicked(
                PickedAttachment(
                    filename = name,
                    mimeType = mime,
                    sizeBytes = size.toLong().coerceAtLeast(bytes.size.toLong()),
                    readBytes = { bytes },
                    previewBytes = preview,
                ),
            )
        } catch (e: Throwable) {
            latestOnError(e.message ?: "Failed to decode attachment")
        }
    }

    return remember {
        object : AttachmentPicker {
            override val supportsCamera: Boolean = true
            override fun pickImage() {
                jsOpenFilePicker("image/*", handleResult) { latestOnError(it) }
            }

            override fun pickFile() {
                jsOpenFilePicker("", handleResult) { latestOnError(it) }
            }

            override fun capturePhoto() {
                jsOpenCameraOverlay(handleResult) { latestOnError(it) }
            }
        }
    }
}

@Composable
actual fun decodeImageBitmap(bytes: ByteArray): ImageBitmap? = remember(bytes) {
    try {
        SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap()
    } catch (_: Throwable) {
        null
    }
}

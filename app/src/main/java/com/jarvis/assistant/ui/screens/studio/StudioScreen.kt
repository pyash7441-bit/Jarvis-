package com.jarvis.assistant.ui.screens.studio

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jarvis.assistant.core.config.AiConfig
import com.jarvis.assistant.core.permissions.PermissionHelper
import com.jarvis.assistant.core.speech.SpeechManager
import com.jarvis.assistant.core.vision.CameraMediaHelper
import com.jarvis.assistant.ui.components.ConfirmDialog
import com.jarvis.assistant.ui.components.PermissionRationaleDialog
import com.jarvis.assistant.ui.theme.JarvisAmber
import com.jarvis.assistant.ui.theme.JarvisEmerald
import com.jarvis.assistant.ui.theme.JarvisRose

@Composable
fun StudioScreen(
    viewModel: StudioViewModel,
    speechManager: SpeechManager,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val speechState by speechManager.state.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraActive by remember { mutableStateOf(false) }
    var useFrontCamera by remember { mutableStateOf(false) }
    var awaitingVoiceTimer by remember { mutableStateOf(false) }
    var triggerCaptureSignal by remember { mutableIntStateOf(0) }

    // Consent / rationale dialogs
    var showCameraRationale by remember { mutableStateOf(false) }
    var showMicRationale by remember { mutableStateOf(false) }
    var pendingConsent by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (granted) {
            cameraActive = true
        } else {
            viewModel.setStatus("Camera permission denied. You can still pick photos from Gallery!")
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            awaitingVoiceTimer = true
            speechManager.startListening(com.jarvis.assistant.core.language.AppLanguage.ENGLISH)
        } else {
            viewModel.setStatus("Mic permission denied. Use the quick 3s/5s timer buttons instead.")
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        viewModel.pickGalleryPhoto(uri)
        cameraActive = false
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.onPdfPicked(uri, uri.lastPathSegment ?: "document.pdf")
        }
    }

    val txtPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        viewModel.loadTextDocument(uri)
    }

    // Listen for voice camera timer result ("3 seconds", "5s", "take photo", etc.)
    LaunchedEffect(speechState.finalTranscript, awaitingVoiceTimer) {
        val transcript = speechState.finalTranscript
        if (awaitingVoiceTimer && !transcript.isNullOrBlank()) {
            val said = transcript.lowercase()
            speechManager.consumeFinalTranscript()
            awaitingVoiceTimer = false
            val secs = Regex("""(\d{1,2})\s*(?:s|sec|second|seconds)?\b""").find(said)
                ?.groupValues?.get(1)?.toIntOrNull()
                ?: if (said.contains("photo") || said.contains("click") || said.contains("snap")) 3 else 5
            viewModel.setStatus("Voice timer set for ${secs.coerceIn(1, 15)}s!")
            viewModel.startCameraCountdown(secs) {
                triggerCaptureSignal++
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onNavigateBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Column {
                Text("Camera & Docs Studio", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Vision, OCR (EN/HI/MR), QR, PDF & Create · Phase 5",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Clear CAMERA ON indicator banner whenever camera preview is active!
        if (cameraActive && hasCameraPermission && uiState.activeSection == StudioSection.CAMERA) {
            Surface(
                color = JarvisEmerald.copy(alpha = 0.2f),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Videocam, contentDescription = "Camera active", tint = JarvisEmerald)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (speechState.isListening) "CAMERA ON · MIC ON" else "CAMERA ON (local preview)",
                            color = JarvisEmerald,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    TextButton(onClick = { cameraActive = false }) { Text("Close") }
                }
            }
        }

        // Section switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StudioSection.entries.forEach { sec ->
                FilterChip(
                    selected = uiState.activeSection == sec,
                    onClick = { viewModel.selectSection(sec) },
                    label = { Text(sec.label) }
                )
            }
        }

        if (uiState.isBusy) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp))
        }

        uiState.statusMessage?.let { msg ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(msg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = viewModel::clearStatus) { Text("OK") }
                }
            }
        }

        when (uiState.activeSection) {
            StudioSection.CAMERA -> CameraSection(
                uiState = uiState,
                cameraActive = cameraActive && hasCameraPermission,
                useFrontCamera = useFrontCamera,
                triggerCaptureSignal = triggerCaptureSignal,
                onOpenCamera = {
                    if (hasCameraPermission) {
                        cameraActive = true
                    } else {
                        showCameraRationale = true
                    }
                },
                onFlipCamera = { useFrontCamera = !useFrontCamera },
                onCaptureBitmap = { bmp ->
                    viewModel.setCapturedBitmap(bmp, "Snapshot captured!")
                    cameraActive = false
                },
                onPickGallery = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onSnapNow = { triggerCaptureSignal++ },
                onVoiceTimer = {
                    if (!cameraActive || !hasCameraPermission) {
                        viewModel.setStatus("Open Camera first to use Voice Timer.")
                    } else if (!PermissionHelper.hasRecordAudioPermission(context)) {
                        showMicRationale = true
                    } else {
                        awaitingVoiceTimer = true
                        speechManager.startListening(com.jarvis.assistant.core.language.AppLanguage.ENGLISH)
                    }
                },
                onQuickTimer = { secs ->
                    if (!cameraActive || !hasCameraPermission) {
                        viewModel.setStatus("Open Camera first to use Timer.")
                    } else {
                        viewModel.startCameraCountdown(secs) { triggerCaptureSignal++ }
                    }
                },
                onSavePhoto = viewModel::saveCapturedPhotoToGallery,
                onQuestionChanged = viewModel::onCameraQuestionChanged,
                onToggleSpeak = viewModel::toggleSpeakCameraResult,
                onScanQrOffline = viewModel::scanQrOffline,
                onReadOcrOffline = viewModel::readTextOffline,
                onRequestDescribe = {
                    pendingConsent = "Send this photo to free Gemini AI to describe/answer? Avoid IDs, faces, or private secrets." to
                        { viewModel.describeCameraAfterConsent() }
                },
                onRequestReceiptScan = {
                    pendingConsent = "Send this bill/receipt photo to free Gemini AI to extract the expense? Avoid bank statements or card numbers." to
                        { viewModel.scanReceiptIntoExpenseAfterConsent() }
                },
                onCopyResult = { text ->
                    clipboard.setText(AnnotatedString(text))
                    viewModel.setStatus("Copied result to clipboard.")
                }
            )

            StudioSection.DOCS -> DocsSection(
                uiState = uiState,
                onPickPdf = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                onPdfQuestionChanged = viewModel::onPdfQuestionChanged,
                onRequestAskPdf = {
                    pendingConsent = "Upload \"${uiState.selectedPdfName ?: "PDF"}\" (max 15 MB) to free Gemini AI? Do not upload bank statements, OTPs, or confidential IDs." to
                        { viewModel.askPdfAfterConsent() }
                },
                onWebUrlChanged = viewModel::onWebUrlChanged,
                onRequestSummarizeWeb = {
                    pendingConsent = "Fetch this web page locally and send its cleaned text to free Gemini AI to summarize?" to
                        { viewModel.summarizeWebPageAfterConsent() }
                },
                onDocTextChanged = viewModel::onDocTextChanged,
                onLoadClipboard = viewModel::loadClipboardSafely,
                onPickTxt = { txtPickerLauncher.launch(arrayOf("text/plain", "text/*")) },
                onRequestProcessText = { label, instruction ->
                    pendingConsent = "Send this text to free Gemini AI to \"$label\"?" to
                        { viewModel.processDocTextAfterConsent(instruction) }
                },
                onCopyResult = { text ->
                    clipboard.setText(AnnotatedString(text))
                    viewModel.setStatus("Copied to clipboard.")
                }
            )

            StudioSection.CREATE -> CreateSection(
                uiState = uiState,
                onPlatformChanged = viewModel::onCaptionPlatformChanged,
                onTopicChanged = viewModel::onCaptionTopicChanged,
                onToneChanged = viewModel::onCaptionToneChanged,
                onGenerateCaptions = viewModel::generateSocialCaptions,
                onImagePromptChanged = viewModel::onImagePromptChanged,
                onRefineFreePrompt = viewModel::refinePromptForFreeTools,
                onGenerateBlazeImage = viewModel::generateImageIfBlaze,
                onCopyText = { text ->
                    clipboard.setText(AnnotatedString(text))
                    viewModel.setStatus("Copied to clipboard.")
                }
            )
        }
    }

    // Rationale & Consent Dialogs
    if (showCameraRationale) {
        PermissionRationaleDialog(
            title = "Allow Camera access?",
            explanation = "Jarvis needs Camera only when you open Camera Studio to scan QR codes, read text offline (EN/HI/MR), take timed photos, or ask about what the camera sees. A green CAMERA ON banner always shows while active.",
            onConfirm = {
                showCameraRationale = false
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            },
            onDismiss = { showCameraRationale = false }
        )
    }

    if (showMicRationale) {
        PermissionRationaleDialog(
            title = "Allow Microphone for Voice Timer?",
            explanation = "Jarvis listens briefly when you tap Voice Timer so you can say '3 seconds' or '10 seconds' hands-free.",
            onConfirm = {
                showMicRationale = false
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            onDismiss = { showMicRationale = false }
        )
    }

    pendingConsent?.let { (message, action) ->
        ConfirmDialog(
            title = "Confirm free AI upload",
            message = message,
            confirmText = "Send",
            onConfirm = {
                pendingConsent = null
                action()
            },
            onDismiss = { pendingConsent = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CameraSection(
    uiState: StudioUiState,
    cameraActive: Boolean,
    useFrontCamera: Boolean,
    triggerCaptureSignal: Int,
    onOpenCamera: () -> Unit,
    onFlipCamera: () -> Unit,
    onCaptureBitmap: (android.graphics.Bitmap) -> Unit,
    onPickGallery: () -> Unit,
    onSnapNow: () -> Unit,
    onVoiceTimer: () -> Unit,
    onQuickTimer: (Int) -> Unit,
    onSavePhoto: () -> Unit,
    onQuestionChanged: (String) -> Unit,
    onToggleSpeak: () -> Unit,
    onScanQrOffline: () -> Unit,
    onReadOcrOffline: (Boolean) -> Unit,
    onRequestDescribe: () -> Unit,
    onRequestReceiptScan: () -> Unit,
    onCopyResult: (String) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            if (cameraActive) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black)
                ) {
                    CameraXPreviewBox(
                        useFrontCamera = useFrontCamera,
                        triggerCaptureSignal = triggerCaptureSignal,
                        onCaptured = onCaptureBitmap,
                        modifier = Modifier.fillMaxSize()
                    )
                    uiState.timerCountdown?.let { secs ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.45f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$secs",
                                style = MaterialTheme.typography.displayLarge,
                                color = Color.White
                            )
                        }
                    }
                    IconButton(
                        onClick = onFlipCamera,
                        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                    ) {
                        Icon(Icons.Rounded.Cameraswitch, contentDescription = "Switch camera", tint = Color.White)
                    }
                }
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(onClick = onSnapNow) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Snap")
                    }
                    OutlinedButton(onClick = onVoiceTimer) {
                        Icon(Icons.Rounded.Mic, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Voice Timer")
                    }
                    OutlinedButton(onClick = { onQuickTimer(3) }) { Text("3s") }
                    OutlinedButton(onClick = { onQuickTimer(10) }) { Text("10s") }
                }
            } else {
                uiState.capturedBitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Captured snapshot",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                    Spacer(Modifier.height(6.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onOpenCamera) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Open Camera")
                    }
                    OutlinedButton(onClick = onPickGallery) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Pick Photo")
                    }
                    if (uiState.capturedBitmap != null) {
                        IconButton(onClick = onSavePhoto) {
                            Icon(Icons.Rounded.Save, contentDescription = "Save to gallery")
                        }
                    }
                }
            }
        }

        // Offline ML Kit Tools (100% private — never leaves phone!)
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Offline On-Device Tools (Private)", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = onScanQrOffline, enabled = uiState.capturedBitmap != null) {
                            Icon(Icons.Rounded.QrCodeScanner, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Scan QR")
                        }
                        OutlinedButton(onClick = { onReadOcrOffline(false) }, enabled = uiState.capturedBitmap != null) {
                            Text("OCR · EN")
                        }
                        OutlinedButton(onClick = { onReadOcrOffline(true) }, enabled = uiState.capturedBitmap != null) {
                            Text("OCR · हिं/मर")
                        }
                    }
                }
            }
        }

        // Consent-gated Cloud Vision & Bill Scanner
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("AI Vision & Live Q&A (Consent Required)", style = MaterialTheme.typography.titleSmall)
                        Switch(checked = uiState.speakCameraResult, onCheckedChange = { onToggleSpeak() })
                    }
                    Text(
                        "Honesty note: Free-tier uses snapshot Q&A (asks before uploading each photo). Toggle above controls spoken reply.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = uiState.cameraQuestion,
                        onValueChange = onQuestionChanged,
                        label = { Text("Ask about this photo (optional)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onRequestDescribe, enabled = uiState.capturedBitmap != null) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Describe / Ask")
                        }
                        OutlinedButton(onClick = onRequestReceiptScan, enabled = uiState.capturedBitmap != null) {
                            Icon(Icons.Rounded.ReceiptLong, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Scan Bill → Expense")
                        }
                    }
                }
            }
        }

        uiState.cameraResult?.let { result ->
            item {
                ResultCard(title = "Result", text = result, onCopy = { onCopyResult(result) })
            }
        }
    }
}

@Composable
private fun CameraXPreviewBox(
    useFrontCamera: Boolean,
    triggerCaptureSignal: Int,
    onCaptured: (android.graphics.Bitmap) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context) }
    val imageCapture = remember { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build() }

    DisposableEffect(useFrontCamera, lifecycleOwner) {
        val future = ProcessCameraProvider.getInstance(context)
        val listener = Runnable {
            val provider = runCatching { future.get() }.getOrNull() ?: return@Runnable
            val preview = Preview.Builder().build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }
            val selector = if (useFrontCamera) {
                CameraSelector.DEFAULT_FRONT_CAMERA
            } else {
                CameraSelector.DEFAULT_BACK_CAMERA
            }
            runCatching {
                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
            }
        }
        future.addListener(listener, ContextCompat.getMainExecutor(context))
        onDispose {
            runCatching { future.get().unbindAll() }
        }
    }

    LaunchedEffect(triggerCaptureSignal) {
        if (triggerCaptureSignal > 0) {
            imageCapture.takePicture(
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageCapturedCallback() {
                    override fun onCaptureSuccess(image: ImageProxy) {
                        val bmp = CameraMediaHelper.imageProxyToBitmap(image)
                        image.close()
                        onCaptured(bmp)
                    }

                    override fun onError(exception: ImageCaptureException) {
                        // Silently ignored; user can retry capture
                    }
                }
            )
        }
    }

    AndroidView(factory = { previewView }, modifier = modifier)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DocsSection(
    uiState: StudioUiState,
    onPickPdf: () -> Unit,
    onPdfQuestionChanged: (String) -> Unit,
    onRequestAskPdf: () -> Unit,
    onWebUrlChanged: (String) -> Unit,
    onRequestSummarizeWeb: () -> Unit,
    onDocTextChanged: (String) -> Unit,
    onLoadClipboard: () -> Unit,
    onPickTxt: () -> Unit,
    onRequestProcessText: (String, String) -> Unit,
    onCopyResult: (String) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // PDF Q&A
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Ask Questions About a PDF (max 15 MB)", style = MaterialTheme.typography.titleSmall)
                    OutlinedButton(onClick = onPickPdf) {
                        Icon(Icons.Rounded.Description, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(uiState.selectedPdfName ?: "Pick PDF Document")
                    }
                    OutlinedTextField(
                        value = uiState.pdfQuestion,
                        onValueChange = onPdfQuestionChanged,
                        label = { Text("Question (blank = summarize PDF)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(onClick = onRequestAskPdf, enabled = uiState.selectedPdfUri != null) {
                        Text("Ask PDF")
                    }
                }
            }
        }

        // Web Page Summarizer
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Summarize a Web Page", style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(
                        value = uiState.webUrl,
                        onValueChange = onWebUrlChanged,
                        label = { Text("https://example.com/article") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Button(onClick = onRequestSummarizeWeb, enabled = uiState.webUrl.isNotBlank()) {
                        Text("Summarize Page")
                    }
                }
            }
        }

        // Copied text / .txt rewrite & summary
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Summarize or Rewrite Text / Document", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onLoadClipboard) {
                            Icon(Icons.Rounded.ContentPaste, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Paste Clipboard")
                        }
                        OutlinedButton(onClick = onPickTxt) { Text("Pick .txt") }
                    }
                    OutlinedTextField(
                        value = uiState.docTextInput,
                        onValueChange = onDocTextChanged,
                        label = { Text("Paste or load text here...") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = { onRequestProcessText("Summarize", "Summarize this text clearly in concise bullet points.") },
                            enabled = uiState.docTextInput.isNotBlank()
                        ) { Text("Summarize") }
                        OutlinedButton(
                            onClick = { onRequestProcessText("Rewrite cleanly", "Rewrite this text so it is clear, polished, and easy to read.") },
                            enabled = uiState.docTextInput.isNotBlank()
                        ) { Text("Polish") }
                        OutlinedButton(
                            onClick = { onRequestProcessText("Simplify", "Explain this text in very simple beginner-friendly words.") },
                            enabled = uiState.docTextInput.isNotBlank()
                        ) { Text("Simplify") }
                    }
                }
            }
        }

        uiState.docResult?.let { result ->
            item {
                ResultCard(title = "Output", text = result, onCopy = { onCopyResult(result) })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateSection(
    uiState: StudioUiState,
    onPlatformChanged: (String) -> Unit,
    onTopicChanged: (String) -> Unit,
    onToneChanged: (String) -> Unit,
    onGenerateCaptions: () -> Unit,
    onImagePromptChanged: (String) -> Unit,
    onRefineFreePrompt: () -> Unit,
    onGenerateBlazeImage: () -> Unit,
    onCopyText: (String) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Social media captions
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Social Media Captions", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Instagram", "LinkedIn", "YouTube", "X").forEach { p ->
                            FilterChip(selected = uiState.captionPlatform == p, onClick = { onPlatformChanged(p) }, label = { Text(p) })
                        }
                    }
                    OutlinedTextField(
                        value = uiState.captionTopic,
                        onValueChange = onTopicChanged,
                        label = { Text("What is your post about?") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = uiState.captionTone,
                        onValueChange = onToneChanged,
                        label = { Text("Tone (friendly, funny, inspiring...)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Button(onClick = onGenerateCaptions, enabled = uiState.captionTopic.isNotBlank()) {
                        Text("Generate Captions")
                    }
                }
            }
        }

        uiState.captionResult?.let { cap ->
            item { ResultCard(title = "Captions", text = cap, onCopy = { onCopyText(cap) }) }
        }

        // AI Image Generation (Honest Blaze gate + Free prompt refiner!)
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("AI Image Generation", style = MaterialTheme.typography.titleSmall)
                    if (!AiConfig.IMAGE_GEN_BLAZE_ENABLED) {
                        Surface(
                            color = JarvisAmber.copy(alpha = 0.16f),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                "Honesty notice: Direct image generation on Firebase uses Gemini Nano Banana models and REQUIRES a paid Blaze plan (all Imagen models shut down Aug 2026). It is safely disabled in AiConfig.kt. Use 'Refine Free Prompt' below to craft a great prompt for free web tools!",
                                style = MaterialTheme.typography.bodySmall,
                                color = JarvisAmber,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = uiState.imagePrompt,
                        onValueChange = onImagePromptChanged,
                        label = { Text("Describe the image idea...") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onRefineFreePrompt, enabled = uiState.imagePrompt.isNotBlank()) {
                            Text("Refine Free Prompt")
                        }
                        if (AiConfig.IMAGE_GEN_BLAZE_ENABLED) {
                            OutlinedButton(onClick = onGenerateBlazeImage, enabled = uiState.imagePrompt.isNotBlank()) {
                                Text("Generate (Blaze)")
                            }
                        }
                    }
                }
            }
        }

        uiState.refinedImagePrompt?.let { prompt ->
            item { ResultCard(title = "Copy-Ready Prompt", text = prompt, onCopy = { onCopyText(prompt) }) }
        }

        uiState.generatedImage?.let { bmp ->
            item {
                Card {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Generated image",
                        modifier = Modifier.fillMaxWidth().height(260.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ResultCard(title: String, text: String, onCopy: () -> Unit) {
    Card {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                IconButton(onClick = onCopy) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy result")
                }
            }
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

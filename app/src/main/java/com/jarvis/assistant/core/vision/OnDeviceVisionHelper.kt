package com.jarvis.assistant.core.vision

import android.graphics.Bitmap
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * 100% on-device, offline, privacy-first ML Kit helpers:
 * - QR / Barcode scanning (never sends camera frames to the cloud!)
 * - OCR text reading for English (Latin) AND Hindi/Marathi (Devanagari script)
 */
object OnDeviceVisionHelper {

    suspend fun scanQrCodes(bitmap: Bitmap): List<String> = suspendCancellableCoroutine { cont ->
        val scanner = BarcodeScanning.getClient()
        val image = InputImage.fromBitmap(bitmap, 0)
        scanner.process(image)
            .addOnSuccessListener { barcodes ->
                val results = barcodes.mapNotNull { it.rawValue?.trim() }.filter { it.isNotEmpty() }.distinct()
                scanner.close()
                if (cont.isActive) cont.resume(results)
            }
            .addOnFailureListener {
                scanner.close()
                if (cont.isActive) cont.resume(emptyList())
            }
    }

    /**
     * Reads text locally on the phone using either Devanagari (Hindi/Marathi) or Latin (English).
     */
    suspend fun recognizeText(
        bitmap: Bitmap,
        useDevanagari: Boolean
    ): Result<String> = suspendCancellableCoroutine { cont ->
        val recognizer = if (useDevanagari) {
            TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
        } else {
            TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        }
        val image = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(image)
            .addOnSuccessListener { result ->
                recognizer.close()
                if (cont.isActive) cont.resume(Result.success(result.text.trim()))
            }
            .addOnFailureListener { err ->
                recognizer.close()
                if (cont.isActive) cont.resume(Result.failure(err))
            }
    }
}

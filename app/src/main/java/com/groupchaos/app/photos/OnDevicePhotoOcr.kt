package com.groupchaos.app.photos

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * Runs 100% bundled offline ML Kit text recognition on a local MediaStore image URI
 * and immediately maps recognized text to structured academic flags (no raw OCR text retained).
 */
object OnDevicePhotoOcr {

    suspend fun detectAcademicFlags(
        context: Context,
        contentUriString: String
    ): List<OcrAcademicFlag> = withContext(Dispatchers.IO) {
        val rawText = recognizeTextSafely(context, Uri.parse(contentUriString)) ?: return@withContext emptyList()
        PhotoOcrClassifier.classify(rawText)
    }

    private suspend fun recognizeTextSafely(context: Context, uri: Uri): String? {
        val inputImage = runCatching { InputImage.fromFilePath(context, uri) }.getOrNull()
            ?: return null

        val client = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        return try {
            suspendCancellableCoroutine { cont ->
                client.process(inputImage)
                    .addOnSuccessListener { result ->
                        if (cont.isActive) cont.resume(result.text)
                    }
                    .addOnFailureListener {
                        if (cont.isActive) cont.resume(null)
                    }
            }
        } finally {
            try {
                client.close()
            } catch (_: Exception) {
                // Ignore close failure
            }
        }
    }
}

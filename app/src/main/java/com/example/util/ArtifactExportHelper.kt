package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private const val TAG = "ArtifactExportHelper"
private const val MAX_IMAGE_DIM = 1280
private const val MAX_DOC_CHARS = 32_000

data class AttachedDocument(
    val fileName: String,
    val content: String,
    val sizeBytes: Int
)

object ArtifactExportHelper {

    suspend fun decodeScaledBitmap(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            val origW = boundsOpts.outWidth
            val origH = boundsOpts.outHeight
            if (origW <= 0 || origH <= 0) return@withContext null

            var sampleSize = 1
            while (origW / sampleSize > MAX_IMAGE_DIM || origH / sampleSize > MAX_IMAGE_DIM) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            val maxSide = maxOf(decoded.width, decoded.height)
            if (maxSide <= MAX_IMAGE_DIM) {
                decoded
            } else {
                val scale = MAX_IMAGE_DIM.toFloat() / maxSide.toFloat()
                val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
                val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode picked image", e)
            null
        }
    }

    suspend fun readAttachedTextDocument(context: Context, uri: Uri): AttachedDocument? =
        withContext(Dispatchers.IO) {
            try {
                var displayName = "dokumen.txt"
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (idx >= 0) {
                                displayName = cursor.getString(idx)?.takeIf { it.isNotBlank() } ?: displayName
                            }
                        }
                    }

                val rawText = context.contentResolver.openInputStream(uri)?.use { stream ->
                    stream.bufferedReader(Charsets.UTF_8).use { reader ->
                        val buffer = CharArray(MAX_DOC_CHARS + 1)
                        val readCount = reader.read(buffer, 0, buffer.size)
                        if (readCount <= 0) "" else String(buffer, 0, readCount.coerceAtMost(MAX_DOC_CHARS))
                    }
                } ?: return@withContext null

                if (rawText.isBlank()) return@withContext null
                val truncated = if (rawText.length >= MAX_DOC_CHARS) {
                    "$rawText\n\n...(dipotong pada $MAX_DOC_CHARS karakter)"
                } else {
                    rawText
                }
                AttachedDocument(
                    fileName = displayName,
                    content = truncated,
                    sizeBytes = rawText.toByteArray(Charsets.UTF_8).size
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed to read attached document", e)
                null
            }
        }

    fun shareArtifactFile(
        context: Context,
        title: String,
        content: String,
        extension: String = "html",
        mimeType: String = "text/html"
    ): Boolean {
        return try {
            val dir = File(context.cacheDir, "shared_artifacts").apply { mkdirs() }
            val safeName = title.lowercase()
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .ifEmpty { "mirzzaicode_karya" }
                .take(40)
            val outFile = File(dir, "$safeName.$extension")
            outFile.writeText(content, Charsets.UTF_8)

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "$title - MirzzAiCode")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Bagikan / Ekspor $title")
            context.startActivity(chooser)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to share artifact file", e)
            false
        }
    }

    val GITHUB_APK_WORKFLOW_TEMPLATE = """
        name: Build MirzzAiCode APK
        on:
          push:
          workflow_dispatch:
        concurrency:
          group: ${'$'}{{ github.workflow }}-${'$'}{{ github.ref }}
          cancel-in-progress: true
        permissions:
          contents: write
        jobs:
          build-apk:
            runs-on: ubuntu-latest
            timeout-minutes: 15
            steps:
              - uses: actions/checkout@v4
              - uses: actions/setup-java@v4
                with:
                  distribution: temurin
                  java-version: 21
              - uses: gradle/actions/setup-gradle@v4
              - name: Accept Android SDK licenses
                run: |
                  SDK_ROOT="${'$'}{ANDROID_HOME:-${'$'}ANDROID_SDK_ROOT}"
                  if [ -n "${'$'}SDK_ROOT" ]; then
                    mkdir -p "${'$'}SDK_ROOT/licenses"
                    printf "\n24333f8a63b6825ea9c5514f83c2829b004d1fee\n8933bad161af4178b1185d1a37fbf41ea5269c55\nd56f5187479451eabf01fb78af6dfcb131a6481e\n" > "${'$'}SDK_ROOT/licenses/android-sdk-license"
                    printf "\n84831b9409646a918e30573bab4c9c91346d8abd\n504667f4c0de7af1a06de9f4b1727b84351f2910\n" > "${'$'}SDK_ROOT/licenses/android-sdk-preview-license"
                  fi
              - name: Restore debug keystore
                run: |
                  if [ -f debug.keystore.base64 ]; then
                    base64 -d debug.keystore.base64 > debug.keystore
                  fi
              - run: chmod +x gradlew
              - name: Build Debug APK
                run: |
                  timeout 12m ./gradlew assembleDebug \
                    --no-daemon \
                    --max-workers=2 \
                    --console=plain \
                    -Dorg.gradle.jvmargs="-Xmx2560m -XX:MaxMetaspaceSize=768m -XX:+UseParallelGC"
              - uses: actions/upload-artifact@v4
                with:
                  name: MirzzAiCode-APK
                  path: app/build/outputs/apk/debug/app-debug.apk
    """.trimIndent()
}

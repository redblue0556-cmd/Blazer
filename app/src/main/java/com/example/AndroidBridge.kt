package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Base64
import android.webkit.JavascriptInterface
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File

class AndroidBridge(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun shareImageAndText(text: String, fileName: String, dataUrl: String) {
        val bytes = decodeDataUrl(dataUrl)
        if (bytes == null) {
            shareText(text)
            return
        }
        try {
            val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                .ifBlank { "block-blazer-score.png" }
            val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
            val file = File(dir, safeName)
            file.writeBytes(bytes)

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            mainHandler.post {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    if (text.isNotBlank()) {
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(
                    shareIntent,
                    context.getString(R.string.share_chooser_title)
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            }
        } catch (_: Exception) {
            shareText(text)
        }
    }

    @JavascriptInterface
    fun shareText(text: String) {
        if (text.isBlank()) return
        mainHandler.post {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            val chooser = Intent.createChooser(
                shareIntent,
                context.getString(R.string.share_chooser_title)
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    @JavascriptInterface
    fun saveImage(fileName: String, dataUrl: String) {
        val bytes = decodeDataUrl(dataUrl)
        if (bytes == null) {
            showToast(context.getString(R.string.image_save_failed))
            return
        }
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .ifBlank { "block-blazer-${System.currentTimeMillis()}.png" }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, safeName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/BlockBlazer"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { it.write(bytes) }
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    showToast(context.getString(R.string.image_saved))
                    return
                }
            } else {
                val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
                File(dir, safeName).writeBytes(bytes)
                showToast(context.getString(R.string.image_saved))
                return
            }
        } catch (_: Exception) {
        }
        showToast(context.getString(R.string.image_save_failed))
    }

    @JavascriptInterface
    fun copyText(text: String) {
        mainHandler.post {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("Block Blazer", text))
            Toast.makeText(context, context.getString(R.string.text_copied), Toast.LENGTH_SHORT).show()
        }
    }

    private fun showToast(message: String) {
        mainHandler.post {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    private fun decodeDataUrl(dataUrl: String): ByteArray? {
        val commaIndex = dataUrl.indexOf(',')
        val base64Part = if (commaIndex >= 0) dataUrl.substring(commaIndex + 1) else dataUrl
        if (base64Part.isBlank()) return null
        return try {
            Base64.decode(base64Part, Base64.DEFAULT)
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}

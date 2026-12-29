package com.example.data.util

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ResponseBody

object DownloadsHelper {

  suspend fun saveToDownloads(
    context: Context,
    rawFileName: String,
    mimeType: String,
    body: ResponseBody
  ): String = withContext(Dispatchers.IO) {
    val fileName = rawFileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val values = ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, fileName)
        put(MediaStore.Downloads.MIME_TYPE, mimeType)
        put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/GitPulse")
        put(MediaStore.Downloads.IS_PENDING, 1)
      }
      val resolver = context.contentResolver
      val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        ?: throw IllegalStateException("No se pudo crear archivo en Descargas")
      resolver.openOutputStream(uri)?.use { out ->
        body.byteStream().use { input -> input.copyTo(out) }
      }
      values.clear()
      values.put(MediaStore.Downloads.IS_PENDING, 0)
      resolver.update(uri, values, null, null)
      "Descargas/GitPulse/$fileName"
    } else {
      val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
      if (!dir.exists()) dir.mkdirs()
      val dest = File(dir, fileName)
      FileOutputStream(dest).use { out ->
        body.byteStream().use { input -> input.copyTo(out) }
      }
      dest.name
    }
  }
}

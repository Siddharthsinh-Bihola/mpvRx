package app.gyrolet.mpvrx.ui.player

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Temporary diagnostics: appends playback seek and position events to Downloads/mpvrx-resume-log.txt. */
object ResumeDebugLog {
  private const val FILE_NAME = "mpvrx-resume-log.txt"
  private val format = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
  private val lock = Any()
  private var uri: Uri? = null
  private var lastPos = Long.MIN_VALUE

  fun log(
    context: Context?,
    message: String,
  ) {
    if (context == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
    runCatching {
      synchronized(lock) {
        val resolver = context.contentResolver
        val target = uri ?: findOrCreate(context).also { uri = it } ?: return
        resolver.openOutputStream(target, "wa")?.use {
          it.write("${format.format(Date())} $message\n".toByteArray())
        }
      }
    }
  }

  /** Logs only large time-pos jumps so the file stays small. */
  fun logPosition(
    context: Context?,
    seconds: Long,
  ) {
    val previous = lastPos
    lastPos = seconds
    if (previous == Long.MIN_VALUE || kotlin.math.abs(seconds - previous) > 3) {
      log(context, "time-pos jump $previous -> $seconds")
    }
  }

  private fun findOrCreate(context: Context): Uri? {
    val resolver = context.contentResolver
    val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
    resolver
      .query(
        collection,
        arrayOf(MediaStore.MediaColumns._ID),
        "${MediaStore.MediaColumns.DISPLAY_NAME}=?",
        arrayOf(FILE_NAME),
        null,
      )?.use { c ->
        if (c.moveToFirst()) return android.content.ContentUris.withAppendedId(collection, c.getLong(0))
      }
    val values =
      ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, FILE_NAME)
        put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
        put(MediaStore.MediaColumns.RELATIVE_PATH, "Download")
      }
    return resolver.insert(collection, values)
  }
}

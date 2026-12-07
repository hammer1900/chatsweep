package com.cleansweep.whatsapp.diagnostics

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import com.cleansweep.whatsapp.WhatsAppScanner
import com.cleansweep.whatsapp.WhatsAppStorage
import com.cleansweep.whatsapp.quarantine.Quarantine
import java.io.File

/**
 * Builds the feedback text and the mail draft. The app has no network code:
 * the user's mail app sends the message, and only when they press send.
 */
object Feedback {

    const val ADDRESS = "ali84908@gmail.com"

    fun report(context: Context): String {
        val (name, code) = AppInfo.version(context)
        val granted = Environment.isExternalStorageManager()
        val mediaRoot = WhatsAppStorage.mediaRoot(Environment.getExternalStorageDirectory())
        val found = mediaRoot.isDirectory

        val folders = if (granted && found) {
            runCatching { WhatsAppScanner(mediaRoot).scanAll() }
                .getOrDefault(emptyList())
                .map { FolderFact(it.folder.label, it.files, it.bytes) }
        } else {
            emptyList()
        }

        val external = context.getExternalFilesDir(null)
        val entries = external?.let {
            runCatching { Quarantine(File(it, "quarantine")).entries() }
                .getOrDefault(emptyList())
        } ?: emptyList()

        return Diagnostics.format(
            DiagnosticsFacts(
                versionName = name,
                versionCode = code,
                androidRelease = Build.VERSION.RELEASE ?: "?",
                sdkInt = Build.VERSION.SDK_INT,
                manufacturer = clean(Build.MANUFACTURER),
                model = clean(Build.MODEL),
                allFilesAccess = granted,
                mediaFolderFound = found,
                folders = folders,
                quarantineFiles = entries.size,
                quarantineBytes = entries.sumOf { it.sizeBytes }
            )
        )
    }

    fun mailIntent(subject: String, body: String): Intent =
        Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$ADDRESS")).apply {
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }

    private fun clean(value: String?): String =
        (value ?: "?").replace('\n', ' ').replace('\r', ' ').take(40)
}

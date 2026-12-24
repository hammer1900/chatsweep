package com.cleansweep.whatsapp

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.util.Locale

/**
 * Constants and pure classifiers for handing a file or link to another app.
 * No network permission is involved: Action VIEW lets the user's chosen app do
 * the work, and the app only grants a read-only URI for one quarantined file.
 */
object OpenActions {
    const val DISCORD_INVITE_CODE = "5XrtjVW6fq"
    const val DISCORD_URL = "https://discord.gg/$DISCORD_INVITE_CODE"

    private val DOCUMENT_EXTS = setOf(
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx",
        "txt", "csv", "rtf", "odt", "ods", "odp"
    )

    private val BLOCKED_EXTS = setOf("apk", "apks", "xapk", "aab")

    private val MIME_BY_EXT = mapOf(
        "pdf" to "application/pdf",
        "doc" to "application/msword",
        "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "xls" to "application/vnd.ms-excel",
        "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "ppt" to "application/vnd.ms-powerpoint",
        "pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "txt" to "text/plain",
        "csv" to "text/csv",
        "rtf" to "application/rtf",
        "odt" to "application/vnd.oasis.opendocument.text",
        "ods" to "application/vnd.oasis.opendocument.spreadsheet",
        "odp" to "application/vnd.oasis.opendocument.presentation",
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "png" to "image/png",
        "webp" to "image/webp",
        "gif" to "image/gif",
        "bmp" to "image/bmp",
        "heic" to "image/heic",
        "heif" to "image/heif",
        "mp4" to "video/mp4",
        "3gp" to "video/3gpp",
        "3gpp" to "video/3gpp",
        "webm" to "video/webm",
        "mkv" to "video/x-matroska",
        "avi" to "video/x-msvideo",
        "m4v" to "video/mp4",
        "mov" to "video/quicktime",
        "mpeg4" to "video/mp4",
        "mp3" to "audio/mpeg",
        "m4a" to "audio/mp4",
        "aac" to "audio/aac",
        "wav" to "audio/wav",
        "ogg" to "audio/ogg",
        "oga" to "audio/ogg",
        "opus" to "audio/opus",
        "flac" to "audio/flac",
        "amr" to "audio/amr"
    )

    fun extension(path: String): String =
        path.substringAfterLast('.', "").lowercase(Locale.US)

    fun isDocument(path: String): Boolean = extension(path) in DOCUMENT_EXTS

    /** The badge on the dark document tile in the deck: PDF, DOCX, XLSX… */
    fun glyph(path: String): String {
        val ext = extension(path).uppercase(Locale.US)
        return ext.ifEmpty { "FILE" }
    }

    fun mimeType(path: String): String =
        MIME_BY_EXT[extension(path)] ?: "application/octet-stream"

    /** APKs would offer an install from Quarantine, so they get no Open action. */
    fun canOpenExternally(path: String): Boolean =
        extension(path) !in BLOCKED_EXTS

    /** Grant one read-only URI to the chosen app; no resolveActivity check. */
    fun openFile(context: Context, file: File, displayName: String): Boolean {
        val uri = FileProvider.getUriForFile(
            context, "${context.packageName}.provider", file
        )
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, mimeType(displayName))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return runCatching {
            context.startActivity(Intent.createChooser(intent, "Open with"))
        }.isSuccess
    }

    /** A grant outlives the tap; revoke it when the quarantine file moves or goes. */
    fun revokeFile(context: Context, file: File) {
        runCatching {
            val uri = FileProvider.getUriForFile(
                context, "${context.packageName}.provider", file
            )
            context.revokeUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    /** Open a link with VIEW; if nothing handles it, copy it so the tap is not wasted. */
    fun openUrlOrCopy(context: Context, url: String): Boolean {
        val opened = runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.isSuccess
        if (!opened) {
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            clipboard?.setPrimaryClip(ClipData.newPlainText("ChatSweep link", url))
        }
        return opened
    }
}

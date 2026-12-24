package com.cleansweep.whatsapp

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.util.Locale

/** Which group a file belongs to in Quarantine. */
enum class FileGroup(val label: String) {
    IMAGES("Images"),
    VIDEOS("Video"),
    DOCUMENTS("Documents"),
    AUDIO("Audio"),
    OTHER("Other")
}

/**
 * Pure classifiers for file kinds and the two external links. No network
 * permission is involved: links are opened with an ACTION_VIEW intent by the
 * user's browser or app; files never leave ChatSweep.
 */
object OpenActions {
    const val DISCORD_INVITE_CODE = "5XrtjVW6fq"
    const val DISCORD_URL = "https://discord.gg/$DISCORD_INVITE_CODE"

    private val DOCUMENT_EXTS = setOf(
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx",
        "txt", "csv", "rtf", "odt", "ods", "odp"
    )
    private val IMAGE_EXTS = setOf(
        "jpg", "jpeg", "png", "webp", "bmp", "gif", "heic", "heif", "avif"
    )
    private val VIDEO_EXTS = setOf(
        "mp4", "3gp", "3gpp", "webm", "mkv", "avi", "m4v", "mov", "mpeg4"
    )
    private val AUDIO_EXTS = setOf(
        "opus", "ogg", "oga", "m4a", "mp3", "aac", "wav", "amr", "flac"
    )

    fun extension(path: String): String =
        path.substringAfterLast('.', "").lowercase(Locale.US)

    fun isDocument(path: String): Boolean = extension(path) in DOCUMENT_EXTS

    /** The badge on the dark document tile: PDF, DOCX, TXT… */
    fun glyph(path: String): String {
        val ext = extension(path).uppercase(Locale.US)
        return ext.ifEmpty { "FILE" }
    }

    fun group(path: String): FileGroup {
        val ext = extension(path)
        return when {
            ext in IMAGE_EXTS -> FileGroup.IMAGES
            ext in VIDEO_EXTS -> FileGroup.VIDEOS
            ext in DOCUMENT_EXTS -> FileGroup.DOCUMENTS
            ext in AUDIO_EXTS -> FileGroup.AUDIO
            else -> FileGroup.OTHER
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

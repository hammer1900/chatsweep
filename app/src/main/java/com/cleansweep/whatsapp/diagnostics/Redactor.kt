package com.cleansweep.whatsapp.diagnostics

/**
 * Best-effort scrubbing for anything read from the OS (exit information) before
 * it is shown or handed to a mail app.
 *
 * Exception messages are dropped entirely before this runs; this is a second
 * line of defence for native frames, descriptions and future call sites.
 * It cannot catch a bare filename with no extension and no slash, so do not
 * claim more than "best effort" in the docs.
 */
object Redactor {

    private val uri = Regex("""content://\S+""")
    private val path = Regex("""(?:/storage|/data|/mnt|/sdcard|/system|/proc)\S*""")
    private val file = Regex(
        """\S+\.(?:mp4|3gp|3gpp|webm|mkv|avi|m4v|mov|mpeg4|jpg|jpeg|png|webp|bmp|gif|heic|heif|avif|""" +
            """opus|ogg|oga|m4a|mp3|aac|wav|amr|flac|pdf|doc|docx|xls|xlsx|ppt|pptx|txt|rtf|zip|apk|csv)\b""",
        RegexOption.IGNORE_CASE
    )

    fun redact(input: String): String = input
        .replace(uri, "<uri>")
        .replace(path, "<path>")
        .replace(file, "<file>")
        .replace("\r", "")
}

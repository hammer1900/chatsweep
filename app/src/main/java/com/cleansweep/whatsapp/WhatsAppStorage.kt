package com.cleansweep.whatsapp

import java.io.File

/**
 * The three places a file can sit inside a WhatsApp media folder.
 *
 * Root and Private are both received media: Private is the subset WhatsApp keeps
 * out of the gallery index. Measured on the reference device, Private holds
 * roughly 60% of incoming video and receives new files every month, so it is an
 * active inbox rather than a cache.
 */
enum class Section { ROOT, SENT, PRIVATE }

/**
 * WhatsApp's media folders, with the display name the X-ray uses.
 *
 * Order is deliberate but not load-bearing: the X-ray ranks by size, so this is
 * only the tie-breaker before the first scan finishes.
 */
enum class MediaFolder(val dirName: String, val label: String) {
    VIDEO("WhatsApp Video", "Video"),
    IMAGES("WhatsApp Images", "Images"),
    DOCUMENTS("WhatsApp Documents", "Documents"),
    AUDIO("WhatsApp Audio", "Audio"),
    VOICE_NOTES("WhatsApp Voice Notes", "Voice notes"),
    VIDEO_NOTES("WhatsApp Video Notes", "Video notes"),
    ANIMATED_GIFS("WhatsApp Animated Gifs", "GIFs"),
    STICKERS("WhatsApp Stickers", "Stickers"),
    WALLPAPER("WallPaper", "Wallpaper"),
    PROFILE_PHOTOS("WhatsApp Profile Photos", "Profile photos"),
    LINKS(".Links", "Link previews"),
    STATUSES(".Statuses", "Statuses"),

    /**
     * Anything under the media root that is not one of the folders above.
     * Synthetic: it has no directory of its own, so [dirName] is empty and
     * every path built from it must guard against `File(root, "")`.
     */
    OTHER("", "Other");

    /** Voice and video notes live in one directory per chat. */
    val isNestedPerChat: Boolean
        get() = this == VOICE_NOTES || this == VIDEO_NOTES

    /** Regenerable, time-limited, always safe to clear. */
    val isCache: Boolean
        get() = this == LINKS || this == STATUSES

    /** The deck can open this folder. Cache and Other have no files to review. */
    val isReviewable: Boolean
        get() = this != OTHER && !isCache
}

/**
 * Where WhatsApp keeps its media, and how to tell which folder and section a
 * file belongs to.
 *
 * `Android/data/com.whatsapp` is deliberately absent: scoped storage blocks it,
 * and that is where the message database lives, so per-chat attribution is
 * impossible for a third-party app. Do not add it, do not fake it in the UI.
 */
object WhatsAppStorage {

    const val PACKAGE = "com.whatsapp"

    /** Relative to the external storage root. */
    const val MEDIA_RELATIVE = "Android/media/$PACKAGE/WhatsApp/Media"

    fun mediaRoot(externalRoot: File): File = File(externalRoot, MEDIA_RELATIVE)

    /**
     * Classify [file] by the media folder and section it sits in, or null when it
     * is outside WhatsApp's media tree.
     */
    fun classify(mediaRoot: File, file: File): Pair<MediaFolder, Section>? {
        val relative = file.relativeToOrNull(mediaRoot) ?: return null
        val parts = relative.path.split(File.separatorChar)
        val folder = MediaFolder.entries.firstOrNull {
            it.dirName.isNotEmpty() && it.dirName == parts.firstOrNull()
        } ?: return null
        val section = when (parts.getOrNull(1)) {
            "Sent" -> Section.SENT
            "Private" -> Section.PRIVATE
            else -> Section.ROOT
        }
        return folder to section
    }

    /** Section of [file] relative to a specific media folder directory. */
    fun sectionWithin(folderDir: File, file: File): Section {
        val relative = file.relativeToOrNull(folderDir)?.path ?: return Section.ROOT
        return when (relative.split(File.separatorChar).firstOrNull()) {
            "Sent" -> Section.SENT
            "Private" -> Section.PRIVATE
            else -> Section.ROOT
        }
    }
}

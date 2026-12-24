package com.cleansweep.whatsapp

import java.io.File
import java.nio.file.Files

/** Apparent bytes and file count for one WhatsApp media folder. */
data class FolderTotal(
    val folder: MediaFolder,
    val bytes: Long,
    val files: Int,
    val bytesBySection: Map<Section, Long>,
    /** Per-directory bytes, used by the synthetic Other row only. */
    val detail: List<Pair<String, Long>> = emptyList(),
    /** Regular files excluding `.nomedia` placeholders; drives the "empty" row copy. */
    val mediaFiles: Int = 0
) {
    fun bytesIn(section: Section): Long = bytesBySection[section] ?: 0L
}

/** One file in a media folder, enough to show it and to decide about it. */
data class MediaFile(
    val path: String,
    val sizeBytes: Long,
    val modifiedAt: Long,
    val section: Section
)

/**
 * One pass over WhatsApp's media tree.
 *
 * Counts every regular file, including `.nomedia` placeholders, so totals
 * reconcile exactly with `find -type f -printf '%s' | awk '{s+=$1}'`. Do not
 * filter anything here: a scanner whose numbers disagree with the shell is
 * useless as a reference.
 *
 * [MediaFolder.OTHER] is the exception to "one directory per folder": it has no
 * directory of its own, and sums everything under the media root that a named
 * folder does not claim. That keeps the X-ray total honest when WhatsApp adds a
 * directory the app does not know (the reference device has `AI Media`).
 */
class WhatsAppScanner(private val mediaRoot: File) {

    fun scanAll(check: () -> Unit = {}): List<FolderTotal> =
        MediaFolder.entries.map { total(it, check) }

    fun exists(folder: MediaFolder): Boolean =
        folder != MediaFolder.OTHER && File(mediaRoot, folder.dirName).isDirectory

    fun total(folder: MediaFolder, check: () -> Unit = {}): FolderTotal {
        if (folder == MediaFolder.OTHER) return otherTotal(check)

        val dir = File(mediaRoot, folder.dirName)
        var bytes = 0L
        var files = 0
        var mediaFiles = 0
        val bySection = mutableMapOf<Section, Long>()

        walk(dir, check) { child ->
            val size = child.length()
            bytes += size
            files++
            if (child.name != ".nomedia") mediaFiles++
            val section = WhatsAppStorage.sectionWithin(dir, child)
            bySection[section] = (bySection[section] ?: 0L) + size
        }

        return FolderTotal(folder, bytes, files, bySection, mediaFiles = mediaFiles)
    }

    /**
     * Every file that sits outside a named media folder, including files
     * directly under the media root. The per-directory breakdown is ranked and
     * capped so a 10k-file tree cannot build an unbounded list.
     */
    private fun otherTotal(check: () -> Unit = {}): FolderTotal {
        check()
        val top = mediaRoot.listFiles()
            ?: return FolderTotal(MediaFolder.OTHER, 0, 0, emptyMap())
        val known = MediaFolder.entries
            .map { it.dirName }
            .filter { it.isNotEmpty() }
            .toSet()

        var bytes = 0L
        var files = 0
        val perDirectory = mutableListOf<Pair<String, Long>>()

        for (child in top) {
            if (Files.isSymbolicLink(child.toPath())) continue
            if (child.isDirectory && child.name in known) continue

            if (child.isDirectory) {
                var inDir = 0L
                walk(child, check) { file ->
                    bytes += file.length()
                    inDir += file.length()
                    files++
                }
                perDirectory += child.name to inDir
            } else {
                bytes += child.length()
                files++
            }
        }

        val ranked = perDirectory.sortedByDescending { it.second }
        val detail = if (ranked.size <= DETAIL_LIMIT) {
            ranked
        } else {
            ranked.take(DETAIL_LIMIT) + (
                "${ranked.size - DETAIL_LIMIT} more" to
                    ranked.drop(DETAIL_LIMIT).sumOf { it.second }
                )
        }

        return FolderTotal(MediaFolder.OTHER, bytes, files, emptyMap(), detail)
    }

    /**
     * Every file in [folder], oldest first, `.nomedia` placeholders excluded.
     * The deck walks this list, so order is part of the contract: the oldest
     * media is the least likely to be wanted.
     */
    fun files(folder: MediaFolder): List<MediaFile> {
        if (folder == MediaFolder.OTHER) return emptyList()

        val dir = File(mediaRoot, folder.dirName)
        val result = mutableListOf<MediaFile>()

        walk(dir) { child ->
            if (child.name == ".nomedia") return@walk
            result += MediaFile(
                path = child.absolutePath,
                sizeBytes = child.length(),
                modifiedAt = child.lastModified(),
                section = WhatsAppStorage.sectionWithin(dir, child)
            )
        }

        return result.sortedBy { it.modifiedAt }
    }

    /**
     * Regular files under [dir], symlinks skipped, one level at a time.
     * [check] runs before each directory and file so a caller can cancel or
     * time out a long scan without changing what is counted.
     */
    private inline fun walk(
        dir: File,
        check: () -> Unit = {},
        visit: (File) -> Unit
    ) {
        val stack = ArrayDeque<File>()
        stack.addLast(dir)
        while (stack.isNotEmpty()) {
            check()
            val children = stack.removeLast().listFiles() ?: continue
            for (child in children) {
                check()
                if (Files.isSymbolicLink(child.toPath())) continue
                if (child.isDirectory) {
                    stack.addLast(child)
                } else {
                    visit(child)
                }
            }
        }
    }

    private companion object {
        const val DETAIL_LIMIT = 10
    }
}

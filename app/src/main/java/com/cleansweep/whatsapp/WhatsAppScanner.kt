package com.cleansweep.whatsapp

import java.io.File

/** Apparent bytes and file count for one WhatsApp media folder. */
data class FolderTotal(
    val folder: MediaFolder,
    val bytes: Long,
    val files: Int,
    val bytesBySection: Map<Section, Long>
) {
    fun bytesIn(section: Section): Long = bytesBySection[section] ?: 0L
}

/**
 * One pass over WhatsApp's media tree.
 *
 * Counts every regular file, including `.nomedia` placeholders, so totals
 * reconcile exactly with `find -type f -printf '%s' | awk '{s+=$1}'`. Do not
 * filter anything here: a scanner whose numbers disagree with the shell is
 * useless as a reference.
 */
class WhatsAppScanner(private val mediaRoot: File) {

    fun scanAll(): List<FolderTotal> = MediaFolder.entries.map { total(it) }

    fun exists(folder: MediaFolder): Boolean = File(mediaRoot, folder.dirName).isDirectory

    fun total(folder: MediaFolder): FolderTotal {
        val dir = File(mediaRoot, folder.dirName)
        var bytes = 0L
        var files = 0
        val bySection = mutableMapOf<Section, Long>()

        val stack = ArrayDeque<File>()
        stack.addLast(dir)
        while (stack.isNotEmpty()) {
            val children = stack.removeLast().listFiles() ?: continue
            for (child in children) {
                if (child.isDirectory) {
                    stack.addLast(child)
                    continue
                }
                val size = child.length()
                bytes += size
                files++
                val section = WhatsAppStorage.sectionWithin(dir, child)
                bySection[section] = (bySection[section] ?: 0L) + size
            }
        }

        return FolderTotal(folder, bytes, files, bySection)
    }
}

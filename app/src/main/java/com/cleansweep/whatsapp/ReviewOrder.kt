package com.cleansweep.whatsapp

/** How a deck review session orders its cards. */
enum class ReviewOrder(val label: String, val shortLabel: String) {
    OLDEST("Oldest first", "oldest"),
    LARGEST("Largest first", "largest");

    companion object {
        fun parse(raw: String?): ReviewOrder =
            entries.firstOrNull { it.name == raw } ?: OLDEST
    }
}

/** Pure scope and ordering helpers shared by the X-ray chooser and the deck. */
object DeckOrder {

    fun filter(files: List<MediaFile>, section: Section?): List<MediaFile> =
        if (section == null) files else files.filter { it.section == section }

    fun sort(files: List<MediaFile>, order: ReviewOrder): List<MediaFile> = when (order) {
        ReviewOrder.OLDEST -> files.sortedWith(
            compareBy<MediaFile> { it.modifiedAt }.thenBy { it.path }
        )

        ReviewOrder.LARGEST -> files.sortedWith(
            compareByDescending<MediaFile> { it.sizeBytes }
                .thenBy { it.modifiedAt }
                .thenBy { it.path }
        )
    }
}

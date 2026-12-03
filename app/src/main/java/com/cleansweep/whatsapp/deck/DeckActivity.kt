package com.cleansweep.whatsapp.deck

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.os.Bundle
import android.os.Environment
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.VideoView
import com.cleansweep.whatsapp.MediaFile
import com.cleansweep.whatsapp.MediaFolder
import com.cleansweep.whatsapp.Section
import com.cleansweep.whatsapp.WhatsAppScanner
import com.cleansweep.whatsapp.WhatsAppStorage
import com.cleansweep.whatsapp.decisions.DecisionStore
import com.cleansweep.whatsapp.decisions.Verdict
import com.cleansweep.whatsapp.quarantine.Quarantine
import com.cleansweep.whatsapp.quarantine.QuarantinedFile
import java.io.File
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.abs

/**
 * Gate 5: the deck. One file at a time, oldest first. Drag left to trash, right
 * to keep, tap to play. Trash moves the file into quarantine, never deletes it,
 * and Undo puts it back.
 *
 * The card follows the finger, tilts, stamps TRASH/KEEP as you pull, then flies
 * off. The next card's image is prefetched so the swap is not a blank flash.
 *
 * Safety rules enforced here, not just documented:
 *  - only files under WhatsAppStorage.mediaRoot can be moved;
 *  - a missing file is skipped rather than treated as an error;
 *  - every trash is reversible until the 24-hour purge;
 *  - gestures only start on the card, so pressing Trash never also plays the file.
 */
class DeckActivity : Activity() {

    private lateinit var mediaRoot: File
    private lateinit var decisions: DecisionStore
    private lateinit var quarantine: Quarantine
    private lateinit var folder: MediaFolder

    private var queue: List<MediaFile> = emptyList()
    private var index = 0
    private val history = ArrayDeque<List<Pair<QuarantinedFile, MediaFile>>>()

    private lateinit var header: TextView
    private lateinit var footer: TextView
    private lateinit var card: FrameLayout
    private lateinit var poster: ImageView
    private lateinit var placeholder: TextView
    private lateinit var video: VideoView
    private lateinit var undoButton: Button
    private lateinit var trashStamp: TextView
    private lateinit var keepStamp: TextView
    private lateinit var dayLine: TextView
    private lateinit var folderLine: TextView

    // Drag state
    private var tracking = false
    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L
    private var velocity: VelocityTracker? = null
    private var animating = false

    /** Tiny cache so the next card is already decoded when the current one leaves. */
    private val bitmaps = object : LinkedHashMap<String, Bitmap>(4, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>): Boolean =
            size > 3
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        mediaRoot = WhatsAppStorage.mediaRoot(Environment.getExternalStorageDirectory())
        folder = runCatching {
            MediaFolder.valueOf(intent?.getStringExtra(EXTRA_FOLDER) ?: MediaFolder.VIDEO.name)
        }.getOrDefault(MediaFolder.VIDEO)
        decisions = DecisionStore(File(filesDir, "decisions.tsv"))
        quarantine = Quarantine(File(getExternalFilesDir(null), "quarantine")).ensure()
        velocity = VelocityTracker.obtain()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 56, 28, 32)
        }

        header = TextView(this).apply {
            textSize = 13f
            typeface = Typeface.MONOSPACE
        }
        root.addView(header)

        dayLine = TextView(this).apply {
            textSize = 12f
            setPadding(0, 8, 0, 0)
            setTextColor(Color.parseColor("#FFB74D"))
            setOnClickListener { confirmBulk(sameDayRun(), "this day") }
        }
        root.addView(dayLine)

        folderLine = TextView(this).apply {
            textSize = 12f
            setPadding(0, 4, 0, 0)
            setTextColor(Color.parseColor("#EF9A9A"))
            setOnClickListener { confirmBulk(queue.drop(index), "this folder") }
        }
        root.addView(folderLine)

        card = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            )
            setPadding(0, 12, 0, 12)
        }

        poster = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        card.addView(poster, matchParent())

        placeholder = TextView(this).apply {
            textSize = 15f
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        card.addView(placeholder, matchParent())

        video = VideoView(this).apply {
            visibility = View.GONE
            isClickable = false
            isFocusable = false
        }
        card.addView(video, matchParent())

        trashStamp = stamp("TRASH", Color.parseColor("#FF5252")).apply {
            rotation = -14f
            alpha = 0f
        }
        card.addView(
            trashStamp,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.START
            ).apply { setMargins(36, 36, 0, 0) }
        )

        keepStamp = stamp("KEEP", Color.parseColor("#69F0AE")).apply {
            rotation = 14f
            alpha = 0f
        }
        card.addView(
            keepStamp,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.END
            ).apply { setMargins(0, 36, 36, 0) }
        )

        root.addView(card)

        val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        buttons.addView(Button(this).apply {
            text = "Trash"
            setOnClickListener { animateOut(-1) }
        }, weight())
        undoButton = Button(this).apply {
            text = "Undo"
            isEnabled = false
        }
        undoButton.setOnClickListener { undo() }
        buttons.addView(undoButton, weight())
        buttons.addView(Button(this).apply {
            text = "Keep"
            setOnClickListener { animateOut(1) }
        }, weight())
        root.addView(buttons)

        footer = TextView(this).apply {
            textSize = 12f
            setPadding(0, 12, 0, 0)
        }
        root.addView(footer)

        root.addView(TextView(this).apply {
            text = "drag: left trash · right keep · tap: play/pause"
            textSize = 11f
            setPadding(0, 8, 0, 0)
        })

        setContentView(root)
        updateFooter()

        thread { loadQueue() }
    }

    // ------------------------------------------------------------------ input

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        val onCard = ev.y >= card.top && ev.y <= card.bottom
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                tracking = onCard && !animating && index < queue.size
                if (tracking) {
                    downX = ev.x
                    downY = ev.y
                    downTime = ev.eventTime
                    velocity?.clear()
                    velocity?.addMovement(ev)
                    card.animate().cancel()
                }
            }

            MotionEvent.ACTION_MOVE -> if (tracking) {
                velocity?.addMovement(ev)
                val dx = ev.x - downX
                card.translationX = dx
                card.rotation = (dx / card.width.coerceAtLeast(1)) * MAX_ROTATION
                showStamps(dx)
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (tracking) {
                tracking = false
                velocity?.addMovement(ev)
                velocity?.computeCurrentVelocity(1000)
                val dx = card.translationX
                val vx = velocity?.xVelocity ?: 0f
                val width = card.width.coerceAtLeast(1)
                val travelled = abs(ev.x - downX) + abs(ev.y - downY)
                val isTap = travelled < TAP_SLOP && ev.eventTime - downTime < TAP_MS

                when {
                    ev.actionMasked == MotionEvent.ACTION_CANCEL -> springBack()
                    dx < -width * DRAG_COMMIT || vx < -FLING_VELOCITY -> animateOut(-1)
                    dx > width * DRAG_COMMIT || vx > FLING_VELOCITY -> animateOut(1)
                    isTap -> {
                        springBack()
                        togglePlayback()
                    }
                    else -> springBack()
                }
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun animateOut(direction: Int) {
        if (animating || index >= queue.size) return
        animating = true
        val width = card.width.coerceAtLeast(1)

        card.animate()
            .translationX(direction * width * 1.6f)
            .rotation(direction * MAX_ROTATION * 1.8f)
            .setDuration(FLY_MS)
            .withEndAction {
                resetCard()
                if (direction < 0) trashCurrent() else keepCurrent()
                animating = false
            }
            .start()
    }

    private fun springBack() {
        card.animate()
            .translationX(0f)
            .rotation(0f)
            .setDuration(SPRING_MS)
            .start()
        trashStamp.animate().alpha(0f).setDuration(SPRING_MS).start()
        keepStamp.animate().alpha(0f).setDuration(SPRING_MS).start()
    }

    private fun resetCard() {
        card.translationX = 0f
        card.rotation = 0f
        trashStamp.alpha = 0f
        keepStamp.alpha = 0f
    }

    private fun showStamps(dx: Float) {
        val threshold = card.width.coerceAtLeast(1) * DRAG_COMMIT
        val strength = (abs(dx) / threshold).coerceIn(0f, 1f)
        if (dx < 0) {
            trashStamp.alpha = strength
            keepStamp.alpha = 0f
        } else {
            keepStamp.alpha = strength
            trashStamp.alpha = 0f
        }
    }

    // ------------------------------------------------------------------ loading

    private fun loadQueue() {
        val scanner = WhatsAppScanner(mediaRoot)
        val pending = scanner.files(folder).filterNot {
            decisions.isDecided(DecisionStore.key(it.path, it.sizeBytes, it.modifiedAt))
        }
        runOnUiThread {
            queue = pending
            index = 0
            show()
        }
    }

    private fun show() {
        stopPlayback()
        resetCard()

        if (index >= queue.size) {
            header.text = "Nothing left in ${folder.label}"
            dayLine.text = ""
            folderLine.text = ""
            poster.setImageDrawable(null)
            placeholder.text = ""
            placeholder.visibility = View.GONE
            updateFooter()
            return
        }

        val current = queue[index]
        if (!File(current.path).isFile) {
            index++
            show()
            return
        }

        header.text = buildString {
            append(folder.label)
            append(" · ")
            append(stamp(current.modifiedAt))
            append(" · ")
            append(size(current.sizeBytes))
            append(" · ")
            append(sectionLabel(current.section))
            append("\n")
            append("${index + 1} / ${queue.size}")
        }

        loadPoster(current)
        prefetchNext()
        updateBulkLines()
        updateFooter()
    }

    private fun loadPoster(file: MediaFile) {
        val kind = kindOf(file.path)
        poster.setImageDrawable(null)
        placeholder.visibility = View.GONE

        when (kind) {
            Kind.IMAGE -> {
                val cached = bitmaps[file.path]
                if (cached != null) {
                    poster.setImageBitmap(cached)
                } else {
                    thread {
                        val bitmap = decodeSampled(file.path)
                        runOnUiThread {
                            if (bitmap != null) putBitmap(file.path, bitmap)
                            if (isCurrent(file.path)) poster.setImageBitmap(bitmap)
                        }
                    }
                }
            }

            Kind.VIDEO -> {
                val cached = bitmaps[file.path]
                if (cached != null) {
                    poster.setImageBitmap(cached)
                } else {
                    thread {
                        val bitmap = frameOf(file.path)
                        runOnUiThread {
                            if (bitmap != null) putBitmap(file.path, bitmap)
                            if (isCurrent(file.path)) poster.setImageBitmap(bitmap)
                        }
                    }
                }
            }

            Kind.AUDIO -> {
                placeholder.text = "Audio · tap to play"
                placeholder.visibility = View.VISIBLE
            }

            Kind.OTHER -> {
                placeholder.text = "No preview"
                placeholder.visibility = View.VISIBLE
            }
        }
    }

    /** Decode the next couple of cards while the user is looking at this one. */
    private fun prefetchNext() {
        for (offset in 1..2) {
            val upcoming = queue.getOrNull(index + offset) ?: continue
            if (bitmaps.containsKey(upcoming.path)) continue
            val kind = kindOf(upcoming.path)
            if (kind != Kind.IMAGE && kind != Kind.VIDEO) continue
            thread {
                val bitmap = if (kind == Kind.IMAGE) decodeSampled(upcoming.path)
                else frameOf(upcoming.path)
                if (bitmap != null) runOnUiThread { putBitmap(upcoming.path, bitmap) }
            }
        }
    }

    private fun putBitmap(path: String, bitmap: Bitmap) {
        bitmaps[path] = bitmap
    }

    private fun isCurrent(path: String): Boolean =
        index < queue.size && queue[index].path == path

    // ------------------------------------------------------------------ actions

    private fun keepCurrent() {
        if (index >= queue.size) return
        val current = queue[index]
        decisions.record(keyOf(current), Verdict.KEEP, System.currentTimeMillis())
        index++
        show()
    }

    private fun trashCurrent() {
        if (index >= queue.size) return
        val current = queue[index]

        if (!isInsideMediaRoot(current.path)) {
            header.text = "Refusing: ${current.path} is outside WhatsApp"
            return
        }

        val entry = quarantine.moveIn(File(current.path), System.currentTimeMillis())
        if (entry == null) {
            index++
            show()
            return
        }

        decisions.record(keyOf(current), Verdict.TRASH, System.currentTimeMillis())
        history.addLast(listOf(entry to current))
        bitmaps.remove(current.path)
        index++
        show()
    }

    // ------------------------------------------------------------------ bulk

    private fun sameDayRun(): List<MediaFile> {
        if (index >= queue.size) return emptyList()
        val day = dayKey(queue[index])
        return queue.drop(index).takeWhile { dayKey(it) == day }
    }

    private fun updateBulkLines() {
        if (index >= queue.size) {
            dayLine.text = ""
            folderLine.text = ""
            return
        }

        val run = sameDayRun()
        dayLine.text = "skip all ${run.size} from ${stamp(queue[index].modifiedAt)} · " +
            size(run.sumOf { it.sizeBytes })

        val remaining = queue.drop(index)
        folderLine.text = "skip the remaining ${remaining.size} in ${folder.label} · " +
            size(remaining.sumOf { it.sizeBytes })
    }

    private fun confirmBulk(files: List<MediaFile>, what: String) {
        if (files.isEmpty()) return
        val bytes = files.sumOf { it.sizeBytes }
        val noun = if (files.size == 1) "file" else "files"

        android.app.AlertDialog.Builder(this)
            .setTitle("Move ${files.size} $noun?")
            .setMessage(
                "${size(bytes)} will move out of $what into quarantine.\n\n" +
                    "Nothing is deleted. Undo restores the whole batch, and the " +
                    "files stay on the phone until you purge."
            )
            .setPositiveButton("Move ${files.size}") { _, _ -> bulkMove(files) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun bulkMove(files: List<MediaFile>) {
        header.text = "Moving ${files.size} files…"
        dayLine.text = ""
        folderLine.text = ""

        thread {
            val batch = mutableListOf<Pair<QuarantinedFile, MediaFile>>()
            for (file in files) {
                if (!isInsideMediaRoot(file.path)) continue
                val now = System.currentTimeMillis()
                val entry = quarantine.moveIn(File(file.path), now)
                decisions.record(keyOf(file), Verdict.TRASH, now)
                bitmaps.remove(file.path)
                if (entry != null) batch += entry to file
            }

            runOnUiThread {
                if (batch.isNotEmpty()) history.addLast(batch)
                index = (index + files.size).coerceAtMost(queue.size)
                show()
            }
        }
    }

    private fun undo() {
        val batch = history.removeLastOrNull() ?: return
        undoButton.isEnabled = false
        header.text = "Restoring ${batch.size}…"
        thread {
            var restored = 0
            for ((entry, file) in batch) {
                if (quarantine.restore(entry)) {
                    decisions.forget(keyOf(file))
                    restored++
                }
            }
            runOnUiThread {
                if (restored > 0) {
                    index = (index - batch.size).coerceAtLeast(0)
                } else {
                    header.text = "Could not restore that batch"
                }
                show()
            }
        }
    }

    // ------------------------------------------------------------------ playback

    private fun togglePlayback() {
        if (index >= queue.size) return
        val current = queue[index]
        val kind = kindOf(current.path)
        if (kind != Kind.VIDEO && kind != Kind.AUDIO) return

        if (video.visibility == View.VISIBLE && video.isPlaying) {
            video.pause()
            return
        }
        if (video.visibility == View.VISIBLE && !video.isPlaying) {
            video.start()
            return
        }

        video.setOnErrorListener { _, _, _ ->
            header.text = "Cannot play this file"
            video.visibility = View.GONE
            poster.visibility = View.VISIBLE
            true
        }
        video.visibility = View.VISIBLE
        video.setVideoPath(current.path)
        video.setOnPreparedListener { mp ->
            mp.isLooping = true
            video.start()
        }
        video.start()
        poster.visibility = View.INVISIBLE
    }

    private fun stopPlayback() {
        runCatching { video.stopPlayback() }
        video.visibility = View.GONE
        poster.visibility = View.VISIBLE
    }

    override fun onPause() {
        super.onPause()
        stopPlayback()
    }

    override fun onDestroy() {
        super.onDestroy()
        velocity?.recycle()
        velocity = null
        bitmaps.clear()
    }

    // ------------------------------------------------------------------ helpers

    private fun updateFooter() {
        val reclaimable = quarantine.entries().sumOf { it.sizeBytes }
        val remaining = (queue.size - index).coerceAtLeast(0)
        footer.text = "${size(reclaimable)} reclaimable · $remaining left in this folder"
        undoButton.isEnabled = history.isNotEmpty()
    }

    private fun isInsideMediaRoot(path: String): Boolean {
        val root = mediaRoot.absolutePath.trimEnd('/')
        return path.startsWith("$root/")
    }

    private enum class Kind { IMAGE, VIDEO, AUDIO, OTHER }

    private fun kindOf(path: String): Kind {
        val ext = path.substringAfterLast('.', "").lowercase(Locale.US)
        return when (ext) {
            "jpg", "jpeg", "png", "webp", "bmp", "gif", "heic", "heif", "avif" -> Kind.IMAGE
            "mp4", "3gp", "3gpp", "webm", "mkv", "avi", "m4v", "mov", "mpeg4" -> Kind.VIDEO
            "opus", "ogg", "oga", "m4a", "mp3", "aac", "wav", "amr", "flac" -> Kind.AUDIO
            else -> Kind.OTHER
        }
    }

    private fun frameOf(path: String): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            retriever.getFrameAtTime(1_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } catch (e: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun decodeSampled(path: String): Bitmap? {
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(path, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= TARGET_PX ||
            bounds.outHeight / (sample * 2) >= TARGET_PX
        ) {
            sample *= 2
        }
        val options = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
        return runCatching { android.graphics.BitmapFactory.decodeFile(path, options) }.getOrNull()
    }

    private fun stamp(text: String, color: Int): TextView = TextView(this).apply {
        this.text = text
        setTextColor(color)
        textSize = 30f
        typeface = Typeface.DEFAULT_BOLD
        letterSpacing = 0.12f
        setPadding(28, 12, 28, 12)
        setBackgroundColor((color and 0x00FFFFFF) or 0x22000000)
    }

    private fun matchParent() = FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.MATCH_PARENT,
        FrameLayout.LayoutParams.MATCH_PARENT
    )

    private fun weight() = LinearLayout.LayoutParams(
        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
    )

    private fun keyOf(file: MediaFile): String =
        DecisionStore.key(file.path, file.sizeBytes, file.modifiedAt)

    private fun sectionLabel(section: Section): String = when (section) {
        Section.ROOT -> "received"
        Section.SENT -> "sent"
        Section.PRIVATE -> "private"
    }

    private fun size(bytes: Long): String = when {
        bytes >= 1L shl 30 -> String.format(Locale.US, "%.2f GB", bytes / 1073741824.0)
        bytes >= 1L shl 20 -> String.format(Locale.US, "%.1f MB", bytes / 1048576.0)
        bytes >= 1L shl 10 -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
        else -> "$bytes B"
    }

    private fun stamp(epochMs: Long): String =
        SimpleDateFormat("d MMM yyyy", Locale.US).format(Date(epochMs))

    private fun dayKey(file: MediaFile): LocalDate =
        Instant.ofEpochMilli(file.modifiedAt).atZone(ZoneId.systemDefault()).toLocalDate()

    private companion object {
        const val EXTRA_FOLDER = "folder"
        const val MAX_ROTATION = 11f
        const val DRAG_COMMIT = 0.28f
        const val FLING_VELOCITY = 900f
        const val TAP_SLOP = 24f
        const val TAP_MS = 250L
        const val FLY_MS = 180L
        const val SPRING_MS = 160L
        const val TARGET_PX = 1080
    }
}

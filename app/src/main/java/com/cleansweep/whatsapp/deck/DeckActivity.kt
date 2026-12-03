package com.cleansweep.whatsapp.deck

import android.app.Activity
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.os.Bundle
import android.os.Environment
import android.view.GestureDetector
import android.view.MotionEvent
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
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

/**
 * Gate 5: the deck. One file at a time, oldest first. Swipe left to trash, right
 * to keep, tap to play. Trash moves the file into quarantine, never deletes it,
 * and Undo puts it back.
 *
 * Safety rules enforced here, not just documented:
 *  - only files under WhatsAppStorage.mediaRoot can be moved;
 *  - a missing file is skipped rather than treated as an error;
 *  - every trash is reversible until the 24-hour purge.
 */
class DeckActivity : Activity() {

    private lateinit var mediaRoot: File
    private lateinit var decisions: DecisionStore
    private lateinit var quarantine: Quarantine
    private lateinit var folder: MediaFolder

    private var queue: List<MediaFile> = emptyList()
    private var index = 0
    private val history = ArrayDeque<Pair<QuarantinedFile, MediaFile>>()

    private lateinit var header: TextView
    private lateinit var footer: TextView
    private lateinit var poster: ImageView
    private lateinit var video: VideoView
    private lateinit var undoButton: Button

    private lateinit var gestureDetector: GestureDetector

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        mediaRoot = WhatsAppStorage.mediaRoot(Environment.getExternalStorageDirectory())
        folder = runCatching {
            MediaFolder.valueOf(intent?.getStringExtra(EXTRA_FOLDER) ?: MediaFolder.VIDEO.name)
        }.getOrDefault(MediaFolder.VIDEO)
        decisions = DecisionStore(File(filesDir, "decisions.tsv"))
        quarantine = Quarantine(File(getExternalFilesDir(null), "quarantine")).ensure()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 64, 32, 40)
        }

        header = TextView(this).apply {
            textSize = 13f
            typeface = android.graphics.Typeface.MONOSPACE
        }
        root.addView(header)

        val preview = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            )
            setPadding(0, 16, 0, 16)
        }

        poster = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        preview.addView(
            poster,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        video = VideoView(this).apply {
            visibility = View.GONE
        }
        preview.addView(
            video,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        root.addView(preview)

        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        buttons.addView(Button(this).apply {
            text = "Trash"
            setOnClickListener { trashCurrent() }
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        undoButton = Button(this).apply {
            text = "Undo"
            isEnabled = false
            setOnClickListener { undo() }
        }
        buttons.addView(undoButton, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        buttons.addView(Button(this).apply {
            text = "Keep"
            setOnClickListener { keepCurrent() }
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(buttons)

        footer = TextView(this).apply {
            textSize = 12f
            setPadding(0, 16, 0, 0)
        }
        root.addView(footer)

        root.addView(TextView(this).apply {
            text = "swipe: left trash · right keep · tap: play/pause"
            textSize = 11f
            setPadding(0, 10, 0, 0)
        })

        setContentView(root)
        updateFooter()

        gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(
                e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float
            ): Boolean {
                if (kotlin.math.abs(velocityX) < SWIPE_VELOCITY) return false
                if (velocityX < 0) trashCurrent() else keepCurrent()
                return true
            }

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                togglePlayback()
                return true
            }
        })

        thread { loadQueue() }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        gestureDetector.onTouchEvent(ev)
        return super.dispatchTouchEvent(ev)
    }

    // ------------------------------------------------------------------ loading

    private fun loadQueue() {
        val scanner = WhatsAppScanner(mediaRoot)
        val all = scanner.files(folder)
        val pending = all.filterNot {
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

        if (index >= queue.size) {
            header.text = "Nothing left in ${folder.label}"
            poster.setImageDrawable(null)
            updateFooter()
            return
        }

        val current = queue[index]
        if (!File(current.path).isFile) {
            // WhatsApp may have removed it since the scan.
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
        updateFooter()
    }

    private fun loadPoster(file: MediaFile) {
        poster.setImageDrawable(null)
        val expected = file.path
        thread {
            val retriever = MediaMetadataRetriever()
            val bitmap: Bitmap? = try {
                retriever.setDataSource(expected)
                retriever.getFrameAtTime(1_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            } catch (e: Exception) {
                null
            } finally {
                runCatching { retriever.release() }
            }
            runOnUiThread {
                if (index < queue.size && queue[index].path == expected) {
                    poster.setImageBitmap(bitmap)
                }
            }
        }
    }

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
        history.addLast(entry to current)
        index++
        show()
    }

    private fun undo() {
        val last = history.removeLastOrNull() ?: return
        val (entry, file) = last
        if (quarantine.restore(entry)) {
            decisions.forget(keyOf(file))
            index = (index - 1).coerceAtLeast(0)
            show()
        } else {
            header.text = "Could not restore ${File(file.path).name}"
        }
    }

    // ------------------------------------------------------------------ playback

    private fun togglePlayback() {
        if (index >= queue.size) return
        val current = queue[index]

        if (video.visibility == View.VISIBLE && video.isPlaying) {
            video.pause()
            return
        }
        if (video.visibility == View.VISIBLE && !video.isPlaying) {
            video.start()
            return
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

    private companion object {
        const val EXTRA_FOLDER = "folder"
        const val SWIPE_VELOCITY = 700f
    }
}

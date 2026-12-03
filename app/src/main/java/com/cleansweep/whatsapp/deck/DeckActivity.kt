package com.cleansweep.whatsapp.deck

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.cleansweep.whatsapp.MediaFile
import com.cleansweep.whatsapp.MediaFolder
import com.cleansweep.whatsapp.Section
import com.cleansweep.whatsapp.WhatsAppScanner
import com.cleansweep.whatsapp.WhatsAppStorage
import com.cleansweep.whatsapp.decisions.DecisionStore
import com.cleansweep.whatsapp.decisions.DuplicateIndex
import com.cleansweep.whatsapp.decisions.FileHash
import com.cleansweep.whatsapp.decisions.Verdict
import com.cleansweep.whatsapp.quarantine.Quarantine
import com.cleansweep.whatsapp.quarantine.QuarantinedFile
import com.cleansweep.whatsapp.ui.ViewStyle
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.abs

/**
 * The deck. Two piles, both oldest first:
 *  - NEW: files that were never decided.
 *  - REVISIT: files whose keep lease expired.
 *
 * Drag left to trash, right to keep, tap to play. Trash moves the file into
 * quarantine; undo puts it back. A keep is a 90-day lease, not a promise.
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
    private lateinit var duplicates: DuplicateIndex
    private lateinit var quarantine: Quarantine
    private lateinit var folder: MediaFolder

    private enum class Pile { NEW, REVISIT }

    private var newFiles: List<MediaFile> = emptyList()
    private var revisitFiles: List<MediaFile> = emptyList()
    private var pile = Pile.NEW
    private var newIndex = 0
    private var revisitIndex = 0

    private data class UndoEntry(
        val pile: Pile,
        val index: Int,
        val quarantined: QuarantinedFile,
        val file: MediaFile
    )

    private val history = ArrayDeque<UndoEntry>()

    private lateinit var header: TextView
    private lateinit var newTab: TextView
    private lateinit var revisitTab: TextView
    private lateinit var duplicateHint: TextView
    private lateinit var footer: TextView
    private lateinit var card: FrameLayout
    private lateinit var poster: ImageView
    private lateinit var placeholder: TextView
    private lateinit var playerView: PlayerView
    private lateinit var player: ExoPlayer
    private lateinit var playerMessage: TextView
    private lateinit var transport: LinearLayout
    private lateinit var seekBar: SeekBar
    private lateinit var timeText: TextView
    private val ticker = Handler(Looper.getMainLooper())
    private lateinit var undoButton: Button
    private lateinit var emptyButton: Button
    private lateinit var trashStamp: TextView
    private lateinit var keepStamp: TextView

    private var tracking = false
    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L
    private var velocity: VelocityTracker? = null
    private var animating = false

    @Volatile
    private var currentHash: String? = null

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
        duplicates = DuplicateIndex(File(filesDir, "kept-hashes.tsv"))
        quarantine = Quarantine(File(getExternalFilesDir(null), "quarantine")).ensure()
        velocity = VelocityTracker.obtain()

        player = ExoPlayer.Builder(this).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = false
            addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    playerMessage.text = "Cannot play this file"
                    playerMessage.visibility = View.VISIBLE
                    poster.visibility = View.VISIBLE
                }
            })
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 48, 28, 28)
            setBackgroundColor(Color.parseColor(ViewStyle.BACKGROUND))
        }

        header = TextView(this).apply {
            textSize = 13f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor(ViewStyle.TEXT))
        }
        root.addView(header)

        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 10, 0, 0)
        }
        newTab = tabView().apply { setOnClickListener { switchTo(Pile.NEW) } }
        tabs.addView(newTab)
        revisitTab = tabView().apply { setOnClickListener { switchTo(Pile.REVISIT) } }
        tabs.addView(revisitTab)
        root.addView(tabs)

        duplicateHint = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor(ViewStyle.WARNING))
            setPadding(0, 8, 0, 0)
            visibility = View.GONE
            setOnClickListener { animateOut(-1) }
        }
        root.addView(duplicateHint)

        card = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            )
            setPadding(0, 10, 0, 10)
        }

        playerView = PlayerView(this).apply {
            useController = false
            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
            setKeepContentOnPlayerReset(true)
            player = this@DeckActivity.player
        }
        card.addView(playerView, matchParent())

        poster = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
        card.addView(poster, matchParent())

        placeholder = TextView(this).apply {
            textSize = 15f
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        card.addView(placeholder, matchParent())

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

        playerMessage = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor(ViewStyle.WARNING))
            setPadding(0, 6, 0, 6)
            visibility = View.GONE
        }
        root.addView(playerMessage)

        transport = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 4, 0, 4)
        }
        seekBar = SeekBar(this).apply {
            max = 1000
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (!fromUser) return
                    val duration = player.duration
                    if (duration > 0) player.seekTo(duration * progress / 1000L)
                }

                override fun onStartTrackingTouch(sb: SeekBar?) = Unit
                override fun onStopTrackingTouch(sb: SeekBar?) = Unit
            })
        }
        timeText = TextView(this).apply {
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor(ViewStyle.MUTED))
            setPadding(dp(10), 0, 0, 0)
        }
        transport.addView(seekBar, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        transport.addView(timeText)
        root.addView(transport)

        val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        buttons.addView(
            ViewStyle.button(this, "Trash", ViewStyle.Kind.DANGER_OUTLINE) { animateOut(-1) },
            weight(endMargin = 8)
        )
        undoButton = ViewStyle.button(this, "Undo", ViewStyle.Kind.NEUTRAL) { undo() }
        undoButton.isEnabled = false
        buttons.addView(undoButton, weight(endMargin = 8))
        buttons.addView(
            ViewStyle.button(this, "Keep", ViewStyle.Kind.PRIMARY) { animateOut(1) },
            weight()
        )
        root.addView(buttons)

        emptyButton = ViewStyle.button(this, "Back to X-ray", ViewStyle.Kind.NEUTRAL) { finish() }
        emptyButton.visibility = View.GONE
        root.addView(emptyButton, block())

        footer = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor(ViewStyle.MUTED))
            setPadding(0, 10, 0, 0)
        }
        root.addView(footer)

        root.addView(TextView(this).apply {
            text = "drag: left trash · right keep · tap: play/pause"
            textSize = 11f
            setTextColor(Color.parseColor(ViewStyle.MUTED))
            setPadding(0, 6, 0, 0)
        })

        setContentView(root)
        thread { loadQueues() }
    }

    // ------------------------------------------------------------------ input

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        val onCard = ev.y >= card.top && ev.y <= card.bottom
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                tracking = onCard && !animating && currentIndex() < currentList().size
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
        if (animating || currentIndex() >= currentList().size) return
        animating = true
        val width = card.width.coerceAtLeast(1)

        card.animate()
            .translationX(direction * width * 1.6f)
            .rotation(direction * MAX_ROTATION * 1.8f)
            .setDuration(FLY_MS)
            .withEndAction {
                card.performHapticFeedback(
                    if (direction < 0) android.view.HapticFeedbackConstants.REJECT
                    else android.view.HapticFeedbackConstants.CONFIRM
                )
                resetCard()
                if (direction < 0) trashCurrent() else keepCurrent()
                animating = false
            }
            .start()
    }

    private fun springBack() {
        card.animate().translationX(0f).rotation(0f).setDuration(SPRING_MS).start()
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

    // ------------------------------------------------------------------ queues

    private fun currentList(): List<MediaFile> =
        if (pile == Pile.NEW) newFiles else revisitFiles

    private fun currentIndex(): Int = if (pile == Pile.NEW) newIndex else revisitIndex

    private fun setIndex(value: Int) {
        if (pile == Pile.NEW) newIndex = value else revisitIndex = value
    }

    private fun remaining(p: Pile): Int {
        val list = if (p == Pile.NEW) newFiles else revisitFiles
        val index = if (p == Pile.NEW) newIndex else revisitIndex
        return (list.size - index).coerceAtLeast(0)
    }

    private fun switchTo(target: Pile) {
        if (target == pile) return
        pile = target
        show()
    }

    private fun loadQueues() {
        val all = WhatsAppScanner(mediaRoot).files(folder)
        val now = System.currentTimeMillis()
        val fresh = ArrayList<MediaFile>()
        val older = ArrayList<MediaFile>()

        for (file in all) {
            val decision = decisions.get(keyOf(file))
            when {
                decision == null -> fresh += file
                decision.verdict == Verdict.KEEP && decision.revisitAfter <= now -> older += file
                else -> Unit
            }
        }

        runOnUiThread {
            newFiles = fresh
            revisitFiles = older
            newIndex = 0
            revisitIndex = 0
            pile = if (fresh.isNotEmpty()) Pile.NEW else Pile.REVISIT
            show()
        }
    }

    private fun show() {
        clearPlayer()
        resetCard()
        updateTabs()

        if (currentIndex() >= currentList().size) {
            val other = if (pile == Pile.NEW) Pile.REVISIT else Pile.NEW
            if (remaining(other) > 0) {
                pile = other
                show()
                return
            }
            showEmpty()
            return
        }

        val current = currentList()[currentIndex()]
        if (!File(current.path).isFile) {
            setIndex(currentIndex() + 1)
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
            append("${currentIndex() + 1} / ${currentList().size}")
        }

        duplicateHint.visibility = View.GONE
        emptyButton.visibility = View.GONE
        loadPoster(current)
        prefetchNext()
        checkDuplicate(current)
        val kind = kindOf(current.path)
        val playable = kind == Kind.VIDEO || kind == Kind.AUDIO
        transport.visibility = if (playable) View.VISIBLE else View.GONE
        if (playable) {
            preparePlayer(current)
            seekBar.progress = 0
            timeText.text = "--:-- / --:--"
        } else {
            clearPlayer()
        }
        updateFooter()
    }

    private fun showEmpty() {
        header.text = if (folder.label.isEmpty()) "Done" else "Nothing left in ${folder.label}"
        duplicateHint.visibility = View.GONE
        poster.setImageDrawable(null)
        poster.visibility = View.VISIBLE
        placeholder.text = "You are caught up.\nNew files will appear here as they arrive."
        placeholder.visibility = View.VISIBLE
        emptyButton.visibility = View.VISIBLE
        updateTabs()
        updateFooter()
    }

    private fun updateTabs() {
        newTab.text = "New ${remaining(Pile.NEW)}"
        revisitTab.text = "Revisit ${remaining(Pile.REVISIT)}"
        styleTab(newTab, pile == Pile.NEW)
        styleTab(revisitTab, pile == Pile.REVISIT)
    }

    private fun styleTab(view: TextView, active: Boolean) {
        view.setTextColor(Color.parseColor(if (active) ViewStyle.PRIMARY else ViewStyle.MUTED))
        view.typeface = if (active) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    // ------------------------------------------------------------------ duplicates

    private fun checkDuplicate(file: MediaFile) {
        currentHash = null
        if (duplicates.isEmpty()) return

        thread {
            val hash = FileHash.sha256(File(file.path)) ?: return@thread
            currentHash = hash
            val existing = duplicates.pathFor(hash) ?: return@thread
            if (existing == file.path) return@thread

            runOnUiThread {
                if (isCurrent(file.path)) {
                    duplicateHint.text =
                        "identical to ${File(existing).name} — tap here to trash this copy"
                    duplicateHint.visibility = View.VISIBLE
                }
            }
        }
    }

    private fun isCurrent(path: String): Boolean {
        val list = currentList()
        return currentIndex() < list.size && list[currentIndex()].path == path
    }

    // ------------------------------------------------------------------ decisions

    private fun keepCurrent() {
        if (currentIndex() >= currentList().size) return
        val current = currentList()[currentIndex()]
        val now = System.currentTimeMillis()

        decisions.recordKeep(keyOf(current), now)

        val known = currentHash
        thread {
            val hash = known ?: FileHash.sha256(File(current.path))
            if (hash != null) duplicates.add(hash, current.path)
        }

        advance()
    }

    private fun trashCurrent() {
        if (currentIndex() >= currentList().size) return
        val current = currentList()[currentIndex()]

        if (!isInsideMediaRoot(current.path)) {
            header.text = "Refusing: ${current.path} is outside WhatsApp"
            return
        }

        val entry = quarantine.moveIn(File(current.path), System.currentTimeMillis())
        if (entry == null) {
            setIndex(currentIndex() + 1)
            show()
            return
        }

        decisions.recordTrash(keyOf(current), System.currentTimeMillis())
        history.addLast(UndoEntry(pile, currentIndex(), entry, current))
        bitmaps.remove(current.path)
        advance()
    }

    private fun undo() {
        val last = history.removeLastOrNull() ?: return
        header.text = "Restoring…"
        thread {
            val restored = quarantine.restore(last.quarantined)
            runOnUiThread {
                if (restored) {
                    decisions.forget(keyOf(last.file))
                    pile = last.pile
                    setIndex(last.index)
                } else {
                    header.text = "Could not restore ${File(last.file.path).name}"
                }
                show()
            }
        }
    }

    private fun advance() {
        setIndex(currentIndex() + 1)
        if (currentIndex() >= currentList().size) {
            val other = if (pile == Pile.NEW) Pile.REVISIT else Pile.NEW
            if (remaining(other) > 0) pile = other
        }
        show()
    }

    // ------------------------------------------------------------------ media

    private fun loadPoster(file: MediaFile) {
        val kind = kindOf(file.path)
        poster.setImageDrawable(null)
        poster.visibility = View.VISIBLE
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
                placeholder.text = "Audio · tap to play\n${File(file.path).name}"
                placeholder.visibility = View.VISIBLE
            }

            Kind.OTHER -> {
                placeholder.text = "No preview\n${File(file.path).name}"
                placeholder.visibility = View.VISIBLE
            }
        }
    }

    private fun prefetchNext() {
        for (offset in 1..2) {
            val upcoming = currentList().getOrNull(currentIndex() + offset) ?: continue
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

    private fun togglePlayback() {
        if (currentIndex() >= currentList().size) return
        val current = currentList()[currentIndex()]
        val kind = kindOf(current.path)
        if (kind != Kind.VIDEO && kind != Kind.AUDIO) return

        if (player.isPlaying) {
            player.pause()
            return
        }
        if (player.playbackState == Player.STATE_READY) {
            revealPlayer()
            player.play()
            return
        }
        preparePlayer(current)
        revealPlayer()
        player.play()
    }

    private fun revealPlayer() {
        poster.visibility = View.INVISIBLE
        placeholder.visibility = View.GONE
        playerMessage.visibility = View.GONE
    }

    /** Prepare in the background so the first tap starts instantly. */
    private fun preparePlayer(file: MediaFile) {
        clearMessage()
        player.stop()
        player.clearMediaItems()
        player.setMediaItem(MediaItem.fromUri(android.net.Uri.fromFile(File(file.path))))
        player.prepare()
        player.playWhenReady = false
    }

    private fun clearPlayer() {
        runCatching {
            player.stop()
            player.clearMediaItems()
        }
        poster.visibility = View.VISIBLE
    }

    private fun clearMessage() {
        playerMessage.visibility = View.GONE
        playerMessage.text = ""
    }

    private val progressTick = object : Runnable {
        override fun run() {
            updateTransport()
            ticker.postDelayed(this, 500)
        }
    }

    private fun updateTransport() {
        val duration = player.duration
        if (duration <= 0) return
        val position = player.currentPosition.coerceIn(0, duration)
        if (!seekBar.isPressed) {
            seekBar.progress = ((position * 1000) / duration).toInt().coerceIn(0, 1000)
        }
        timeText.text = "${clock(position)} / ${clock(duration)}"
    }

    private fun clock(ms: Long): String {
        val total = ms / 1000
        return String.format(Locale.US, "%d:%02d", total / 60, total % 60)
    }

    override fun onResume() {
        super.onResume()
        ticker.post(progressTick)
    }

    override fun onPause() {
        super.onPause()
        ticker.removeCallbacks(progressTick)
        runCatching { player.pause() }
        poster.visibility = View.VISIBLE
    }

    override fun onDestroy() {
        super.onDestroy()
        ticker.removeCallbacksAndMessages(null)
        runCatching { player.release() }
        velocity?.recycle()
        velocity = null
        bitmaps.clear()
    }

    // ------------------------------------------------------------------ helpers

    private fun updateFooter() {
        val reclaimable = quarantine.entries().sumOf { it.sizeBytes }
        footer.text = "${size(reclaimable)} reclaimable · ${remaining(Pile.NEW)} new · " +
            "${remaining(Pile.REVISIT)} to revisit"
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

    private fun tabView(): TextView = TextView(this).apply {
        textSize = 15f
        setTextColor(Color.parseColor(ViewStyle.MUTED))
        gravity = Gravity.CENTER_VERTICAL
        minHeight = dp(48)
        setPadding(0, dp(8), dp(32), dp(8))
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

    private fun weight(endMargin: Int = 0) = LinearLayout.LayoutParams(
        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
    ).apply { marginEnd = dp(endMargin) }

    private fun block() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(12) }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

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

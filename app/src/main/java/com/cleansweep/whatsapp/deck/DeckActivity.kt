package com.cleansweep.whatsapp.deck

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.cleansweep.whatsapp.Bytes
import com.cleansweep.whatsapp.MediaFile
import com.cleansweep.whatsapp.MediaFolder
import com.cleansweep.whatsapp.OpenActions
import com.cleansweep.whatsapp.PdfRender
import com.cleansweep.whatsapp.ScanState
import com.cleansweep.whatsapp.Section
import com.cleansweep.whatsapp.DeckOrder
import com.cleansweep.whatsapp.ReviewOrder
import com.cleansweep.whatsapp.WhatsAppScanner
import com.cleansweep.whatsapp.WhatsAppStorage
import com.cleansweep.whatsapp.decisions.Decision
import com.cleansweep.whatsapp.decisions.DecisionStore
import com.cleansweep.whatsapp.decisions.DuplicateIndex
import com.cleansweep.whatsapp.decisions.FileHash
import com.cleansweep.whatsapp.decisions.Verdict
import com.cleansweep.whatsapp.quarantine.Quarantine
import com.cleansweep.whatsapp.quarantine.QuarantineActivity
import com.cleansweep.whatsapp.quarantine.QuarantinedFile
import com.cleansweep.whatsapp.ui.Insets
import com.cleansweep.whatsapp.ui.PdfPagerView
import com.cleansweep.whatsapp.ui.StateCopy
import com.cleansweep.whatsapp.ui.ViewStyle
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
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
 *  - every trash is reversible until the three-day purge;
 *  - gestures only start on the card, so pressing Trash never also plays the file.
 */
class DeckActivity : Activity() {

    private lateinit var mediaRoot: File
    private lateinit var decisions: DecisionStore
    private lateinit var duplicates: DuplicateIndex
    private lateinit var quarantine: Quarantine
    private lateinit var folder: MediaFolder
    private var sectionFilter: Section? = null
    private lateinit var order: ReviewOrder

    private enum class Pile { NEW, REVISIT }

    private var newFiles: List<MediaFile> = emptyList()
    private var revisitFiles: List<MediaFile> = emptyList()
    private var pile = Pile.NEW
    private var newIndex = 0
    private var revisitIndex = 0

    /**
     * One reversible action. A keep can be taken back before the session ends;
     * a trash can be restored from quarantine. [previous] is the decision the
     * file had before this action, so undo can put it back instead of guessing.
     */
    private sealed class HistoryEntry {
        abstract val pile: Pile
        abstract val index: Int
        abstract val file: MediaFile
        abstract val previous: Decision?

        data class Kept(
            override val pile: Pile,
            override val index: Int,
            override val file: MediaFile,
            override val previous: Decision?
        ) : HistoryEntry()

        data class Trashed(
            override val pile: Pile,
            override val index: Int,
            override val file: MediaFile,
            override val previous: Decision?,
            val quarantined: QuarantinedFile,
            val duplicate: Boolean
        ) : HistoryEntry()
    }

    private val history = ArrayDeque<HistoryEntry>()

    private lateinit var header: TextView
    private lateinit var caption: LinearLayout
    private lateinit var sizeLabel: TextView
    private lateinit var metaLabel: TextView
    private lateinit var positionBar: LinearLayout
    private lateinit var positionFill: View
    private lateinit var positionRest: View
    private lateinit var newTab: TextView
    private lateinit var revisitTab: TextView
    private lateinit var duplicateHint: Button
    private lateinit var footer: TextView
    private lateinit var card: FrameLayout
    private lateinit var poster: ImageView
    private lateinit var placeholder: TextView
    private lateinit var pdfPreview: ImageView
    private lateinit var documentTile: LinearLayout
    private lateinit var documentGlyph: TextView
    private lateinit var documentName: TextView
    private lateinit var deckHint: TextView
    private var hintSeen = false
    private var hintVisible = false
    private lateinit var playerView: PlayerView
    private lateinit var player: ExoPlayer
    private lateinit var playerMessage: TextView
    private lateinit var transport: LinearLayout
    private lateinit var seekBar: SeekBar
    private lateinit var timeText: TextView
    private val ticker = Handler(Looper.getMainLooper())
    private lateinit var undoButton: LinearLayout
    private lateinit var undoLabel: TextView
    private lateinit var undoCount: TextView
    private lateinit var trashButton: Button
    private lateinit var keepButton: Button
    private lateinit var emptyButton: Button
    private lateinit var doneButton: Button
    private lateinit var dragGlow: DragGlowView

    private val trashGlowColor: Int = Color.parseColor(ViewStyle.DANGER_TEXT)
    private val keepGlowColor: Int = Color.parseColor(ViewStyle.PRIMARY)

    private val tally = SessionTally()
    private var summaryDialog: Dialog? = null
    private var pdfDialog: Dialog? = null
    private var duplicateTrashPending = false
    private var loading = true
    /** True when All Files Access is off, so the deck waits instead of claiming "caught up". */
    private var noAccess = false
    private var undoing = false

    private var tracking = false
    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L
    private var velocity: VelocityTracker? = null
    private var animating = false

    /** Hash per card path, so a slow hash can never land on the next card. */
    private val hashes = ConcurrentHashMap<String, String>()

    private val bitmaps = object : LinkedHashMap<String, Bitmap>(4, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>): Boolean =
            size > 3
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            setRecentsScreenshotEnabled(false)
        }

        mediaRoot = resolveMediaRoot()
        folder = runCatching {
            MediaFolder.valueOf(intent?.getStringExtra(EXTRA_FOLDER) ?: MediaFolder.VIDEO.name)
        }.getOrDefault(MediaFolder.VIDEO)
        sectionFilter = intent?.getStringExtra(EXTRA_SECTION)?.let {
            runCatching { Section.valueOf(it) }.getOrNull()
        }
        order = ReviewOrder.parse(intent?.getStringExtra(EXTRA_ORDER))
        decisions = DecisionStore.shared(File(filesDir, "decisions.tsv"))
        duplicates = DuplicateIndex.shared(File(filesDir, "kept-hashes.tsv"))
        val externalRoot = getExternalFilesDir(null)
        if (externalRoot == null) {
            finish()
            return
        }
        quarantine = Quarantine(File(externalRoot, "quarantine")).ensure()
        velocity = VelocityTracker.obtain()
        hintSeen = getSharedPreferences("onboarding", MODE_PRIVATE)
            .getBoolean("seen_deck_hint_v1", false)

        player = ExoPlayer.Builder(this)
            .setRenderersFactory(DefaultRenderersFactory(this).setEnableDecoderFallback(true))
            .build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = false
            addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    playerMessage.text = unplayableMessage()
                    playerMessage.visibility = View.VISIBLE
                    poster.visibility = View.VISIBLE
                }
            })
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(24), dp(16), dp(12))
            setBackgroundColor(Color.parseColor(ViewStyle.BACKGROUND))
        }

        header = TextView(this).apply {
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor(ViewStyle.MUTED))
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        doneButton = ViewStyle.button(this, "Done", ViewStyle.Kind.NEUTRAL) { endSession() }.apply {
            isEnabled = false
        }
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        headerRow.addView(header, weight(1f))
        headerRow.addView(
            doneButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(12) }
        )
        root.addView(headerRow)
        header.text = "Scanning ${folder.label}…"

        positionBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = ViewStyle.background(ViewStyle.SURFACE_VARIANT, 2f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(4)
            ).apply {
                topMargin = dp(8)
            }
        }
        positionFill = View(this).apply {
            background = ViewStyle.background(ViewStyle.PRIMARY, 2f)
        }
        positionRest = View(this)
        positionBar.addView(
            positionFill,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0f)
        )
        positionBar.addView(
            positionRest,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
        )
        positionBar.visibility = View.GONE
        root.addView(positionBar)

        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 10, 0, 0)
        }
        newTab = tabView().apply { setOnClickListener { switchTo(Pile.NEW) } }
        tabs.addView(newTab)
        revisitTab = tabView().apply { setOnClickListener { switchTo(Pile.REVISIT) } }
        tabs.addView(
            revisitTab,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(28) }
        )
        root.addView(tabs)

        duplicateHint = ViewStyle.button(this, "", ViewStyle.Kind.NEUTRAL) {
            if (!animating && !undoing && currentIndex() < currentList().size) {
                duplicateTrashPending = true
                animateOut(-1)
            }
        }.apply {
            textSize = 13f
            setTextColor(Color.parseColor(ViewStyle.WARNING))
            background = ViewStyle.outline(ViewStyle.WARNING)
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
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
            // Do not leave the last decoded frame on the surface when the media
            // item is reset: that frame is the "ghost" seen under the next card.
            setKeepContentOnPlayerReset(false)
            visibility = View.GONE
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

        pdfPreview = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            visibility = View.GONE
        }
        card.addView(pdfPreview, matchParent())

        documentGlyph = TextView(this).apply {
            textSize = 38f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(ViewStyle.PRIMARY))
            gravity = Gravity.CENTER
        }
        documentName = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.parseColor(ViewStyle.TEXT))
            gravity = Gravity.CENTER
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
            setPadding(dp(20), dp(12), dp(20), 0)
        }
        documentTile = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = ViewStyle.background(ViewStyle.SURFACE_VARIANT, 16f)
            setPadding(dp(16), dp(16), dp(16), dp(16))
            visibility = View.GONE
        }
        documentTile.addView(documentGlyph)
        documentTile.addView(documentName)
        card.addView(documentTile, matchParent())

        deckHint = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.parseColor(ViewStyle.TEXT))
            gravity = Gravity.CENTER
            setLineSpacing(dp(2).toFloat(), 1f)
            background = ViewStyle.background(ViewStyle.SURFACE, 12f)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            visibility = View.GONE
        }
        card.addView(
            deckHint,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.CENTER_HORIZONTAL
            ).apply { topMargin = dp(12) }
        )

        dragGlow = DragGlowView(this).apply { alpha = 0f }
        card.addView(dragGlow, matchParent())

        root.addView(card)

        caption = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(12), 0, dp(8))
        }
        sizeLabel = TextView(this).apply {
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(ViewStyle.TEXT))
        }
        metaLabel = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor(ViewStyle.MUTED))
            setPadding(0, dp(2), 0, 0)
        }
        caption.addView(sizeLabel)
        caption.addView(metaLabel)
        caption.visibility = View.GONE
        root.addView(caption)

        // The queue bar vacated this slot; the scrubber takes it so a finger
        // leaving the timeline is still above Trash/Keep on the dock.
        transport = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(8))
        }
        seekBar = SeekBar(this).apply {
            max = 1000
            minimumHeight = dp(48)
            contentDescription = "Seek position"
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
        transport.addView(seekBar, LinearLayout.LayoutParams(0, dp(48), 1f))
        transport.addView(timeText)
        transport.visibility = View.GONE
        root.addView(transport)

        playerMessage = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor(ViewStyle.WARNING))
            setPadding(0, 6, 0, 6)
            visibility = View.GONE
        }
        root.addView(playerMessage)

        val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

        trashButton = ViewStyle.button(this, "Trash", ViewStyle.Kind.DANGER_OUTLINE) {
            animateOut(-1)
        }.apply {
            minHeight = dockMinHeight()
            setPadding(dp(4), dp(8), dp(4), dp(8))
            background = ViewStyle.outline(ViewStyle.DANGER, 24f)
            setTextColor(Color.parseColor(ViewStyle.DANGER_TEXT))
            textSize = 15f
        }
        buttons.addView(trashButton, weight(1f, endMargin = 8))

        // The count gets its own line. An inline "Undo · 3" cannot survive 200%
        // font scale in this column, and a corner badge collides with the label.
        undoButton = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = dockUndoOutline()
            isClickable = true
            isFocusable = true
            minimumHeight = dockMinHeight()
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setOnClickListener { undo() }
        }
        undoLabel = TextView(this).apply {
            text = "Undo"
            textSize = 15f
            setTextColor(Color.parseColor(ViewStyle.TEXT))
            gravity = Gravity.CENTER
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        undoCount = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor(ViewStyle.MUTED))
            gravity = Gravity.CENTER
            visibility = View.GONE
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        undoButton.addView(undoLabel)
        undoButton.addView(undoCount)
        undoButton.isEnabled = false
        buttons.addView(undoButton, weight(1f, endMargin = 8))

        keepButton = ViewStyle.button(this, "Keep", ViewStyle.Kind.PRIMARY) { animateOut(1) }
            .apply {
                minHeight = dockMinHeight()
                setPadding(dp(4), dp(8), dp(4), dp(8))
                background = ViewStyle.background(ViewStyle.PRIMARY, 24f)
                textSize = 15f
            }
        buttons.addView(keepButton, weight(1f))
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

        Insets.edgeToEdge(this, root)
        setContentView(root)
        thread { loadQueues() }
    }

    // ------------------------------------------------------------------ input

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        val onCard = ev.y >= card.top && ev.y <= card.bottom
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (hintVisible) dismissHint()
                tracking = !noAccess && !undoing && onCard && !animating &&
                    currentIndex() < currentList().size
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
                showDragGlow(dx)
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
        if (noAccess || animating || undoing || currentIndex() >= currentList().size) return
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
                // Clear the flag before recording the action, so the footer
                // reflects the new history immediately and Undo cannot race it.
                animating = false
                if (direction < 0) trashCurrent() else keepCurrent()
            }
            .start()
    }

    private fun springBack() {
        card.animate().translationX(0f).rotation(0f).setDuration(SPRING_MS).start()
        dragGlow.animate().alpha(0f).setDuration(SPRING_MS).start()
    }

    private fun resetCard() {
        card.translationX = 0f
        card.rotation = 0f
        dragGlow.animate().cancel()
        dragGlow.alpha = 0f
    }

    private fun showDragGlow(dx: Float) {
        val threshold = card.width.coerceAtLeast(1) * DRAG_COMMIT
        val strength = (abs(dx) / threshold).coerceIn(0f, 1f)
        dragGlow.setGlowColor(if (dx < 0) trashGlowColor else keepGlowColor)
        dragGlow.alpha = strength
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
        if (undoing || animating) return
        if (target == pile) return
        pile = target
        show()
    }

    private fun loadQueues() {
        if (!Environment.isExternalStorageManager()) {
            runOnUiThread {
                noAccess = true
                loading = false
                showNoAccess()
            }
            return
        }
        noAccess = false
        val all = DeckOrder.sort(
            DeckOrder.filter(WhatsAppScanner(mediaRoot).files(folder), sectionFilter),
            order
        )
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
            loading = false
            doneButton.isEnabled = true
            show()
        }
    }

    private fun show() {
        duplicateTrashPending = false
        clearPlayer()
        clearMessage()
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

        header.text = "${folder.label} · ${sectionLabel(current.section)} · ${order.shortLabel}"
        header.contentDescription =
            "${folder.label}, ${sectionLabel(current.section)}, ${order.label}, " +
                "${currentIndex() + 1} of ${currentList().size}"
        caption.visibility = View.VISIBLE
        positionBar.visibility = View.VISIBLE
        sizeLabel.text = Bytes.format(current.sizeBytes)
        metaLabel.text =
            "${stamp(current.modifiedAt)} · ${currentIndex() + 1} / ${currentList().size}"
        updatePosition()

        duplicateHint.visibility = View.GONE
        emptyButton.visibility = View.GONE
        loadPoster(current)
        prefetchNext()
        checkDuplicate(current)
        val kind = kindOf(current.path)
        val playable = kind == Kind.VIDEO || kind == Kind.AUDIO
        transport.visibility = if (playable) View.VISIBLE else View.GONE
        if (playable) {
            // Parse nothing until the user asks to play. A card can arrive from
            // any WhatsApp sender, and every parser is attack surface.
            seekBar.progress = 0
            timeText.text = "--:-- / --:--"
        } else {
            clearPlayer()
        }
        if (!hintSeen && !hintVisible) showHint(playable)
        updateFooter()
    }

    private fun showHint(playable: Boolean) {
        deckHint.text = if (playable) {
            "Drag left to trash, drag right to keep\nTap to play"
        } else {
            "Drag left to trash, drag right to keep"
        }
        deckHint.visibility = View.VISIBLE
        hintVisible = true
    }

    private fun dismissHint() {
        if (!hintVisible) return
        hintVisible = false
        deckHint.visibility = View.GONE
        if (!hintSeen) {
            hintSeen = true
            getSharedPreferences("onboarding", MODE_PRIVATE).edit()
                .putBoolean("seen_deck_hint_v1", true)
                .commit()
        }
    }

    private fun hideHint() {
        hintVisible = false
        if (::deckHint.isInitialized) deckHint.visibility = View.GONE
    }

    private fun showEmpty() {
        val scope = buildString {
            append(folder.label)
            sectionFilter?.let { append(" · ${sectionLabel(it)}") }
        }
        header.text = if (folder.label.isEmpty()) "Done" else "Nothing left in $scope"
        header.contentDescription = header.text
        caption.visibility = View.GONE
        positionBar.visibility = View.GONE
        duplicateHint.visibility = View.GONE
        transport.visibility = View.GONE
        playerMessage.visibility = View.GONE
        hideHint()
        documentTile.visibility = View.GONE
        pdfPreview.visibility = View.GONE
        clearPlayer()
        poster.setImageDrawable(null)
        poster.visibility = View.VISIBLE
        placeholder.text = StateCopy.EMPTY
        placeholder.visibility = View.VISIBLE
        emptyButton.visibility = View.VISIBLE
        if (tally.isEmpty) {
            emptyButton.text = "Back to X-ray"
            emptyButton.setOnClickListener { finish() }
        } else {
            emptyButton.text = "See session summary"
            emptyButton.setOnClickListener { showSummary() }
        }
        updateTabs()
        updateFooter()
    }

    /**
     * All Files Access can be revoked while this screen is in the back stack.
     * Without the grant the scanner returns nothing, so the deck must say why
     * instead of showing the "caught up" state, which reads as a broken app.
     */
    private fun showNoAccess() {
        clearPlayer()
        resetCard()
        header.text = "All Files Access is off"
        header.contentDescription = header.text
        caption.visibility = View.GONE
        positionBar.visibility = View.GONE
        duplicateHint.visibility = View.GONE
        transport.visibility = View.GONE
        playerMessage.visibility = View.GONE
        hideHint()
        documentTile.visibility = View.GONE
        pdfPreview.visibility = View.GONE
        poster.setImageDrawable(null)
        poster.visibility = View.VISIBLE
        placeholder.text = StateCopy.PERMISSION
        placeholder.visibility = View.VISIBLE
        emptyButton.text = "Open settings"
        emptyButton.visibility = View.VISIBLE
        emptyButton.setOnClickListener { openAllFilesSettings() }
        newFiles = emptyList()
        revisitFiles = emptyList()
        newIndex = 0
        revisitIndex = 0
        updateTabs()
        updateFooter()
    }

    private fun openAllFilesSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            Uri.parse("package:$packageName")
        )
        runCatching { startActivity(intent) }.onFailure {
            runCatching {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        }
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
        if (duplicates.isEmpty()) return

        thread {
            val hash = FileHash.sha256(File(file.path)) ?: return@thread
            if (!isCurrent(file.path)) return@thread
            hashes[file.path] = hash

            val twins = duplicates.pathsFor(hash)
            runOnUiThread {
                if (!isCurrent(file.path)) return@runOnUiThread
                val existing = twins.firstOrNull { twin ->
                    twin != file.path &&
                        isStillKept(twin) &&
                        // The glossary calls Sent the cheap pile: never suggest
                        // deleting a received copy and keeping the sent one.
                        (file.section == Section.SENT ||
                            File(twin).parentFile?.name != "Sent")
                } ?: return@runOnUiThread

                duplicateHint.text = "Identical to ${File(existing).name} · trash this copy"
                duplicateHint.visibility = View.VISIBLE
            }
        }
    }

    /** The badge may only point at a file that still exists and is still kept. */
    private fun isStillKept(path: String): Boolean {
        val twin = File(path)
        if (!twin.isFile) return false
        val decision = decisions.get(
            DecisionStore.key(path, twin.length(), twin.lastModified())
        ) ?: return false
        return decision.verdict == Verdict.KEEP
    }

    private fun isCurrent(path: String): Boolean {
        val list = currentList()
        return currentIndex() < list.size && list[currentIndex()].path == path
    }

    // ------------------------------------------------------------------ decisions

    private fun keepCurrent() {
        if (currentIndex() >= currentList().size) return
        val current = currentList()[currentIndex()]
        val key = keyOf(current)
        val previous = decisions.get(key)
        val now = System.currentTimeMillis()

        val saved = runCatching { decisions.recordKeep(key, now) }.isSuccess
        if (!saved) {
            header.text = "Could not save the decision"
            return
        }
        tally.keep(current.sizeBytes)
        history.addLast(HistoryEntry.Kept(pile, currentIndex(), current, previous))

        val known = hashes[current.path]
        thread {
            val hash = known ?: FileHash.sha256(File(current.path))
            if (hash != null) {
                duplicates.add(hash, current.path)
                // Undo may have landed while this hash was being computed.
                if (decisions.get(key)?.verdict != Verdict.KEEP) {
                    duplicates.removePath(current.path)
                    hashes.remove(current.path)
                } else {
                    // The next card may have been checked before this entry
                    // landed, so give it a second look now that the index has it.
                    runOnUiThread {
                        val list = currentList()
                        val index = currentIndex()
                        if (index < list.size) checkDuplicate(list[index])
                    }
                }
            }
        }

        advance()
    }

    private fun trashCurrent() {
        if (currentIndex() >= currentList().size) return
        val current = currentList()[currentIndex()]

        if (!isInsideMediaRoot(current.path)) {
            duplicateTrashPending = false
            header.text = "Refusing: ${current.path} is outside WhatsApp"
            return
        }

        val entry = try {
            quarantine.moveIn(File(current.path), System.currentTimeMillis())
        } catch (e: Exception) {
            duplicateTrashPending = false
            header.text = "Could not move ${File(current.path).name}"
            return
        }
        if (entry == null) {
            duplicateTrashPending = false
            setIndex(currentIndex() + 1)
            show()
            return
        }

        val wasDuplicate = duplicateTrashPending
        val key = keyOf(current)
        val previous = decisions.get(key)
        duplicateTrashPending = false
        decisions.recordTrash(key, System.currentTimeMillis())
        history.addLast(
            HistoryEntry.Trashed(pile, currentIndex(), current, previous, entry, wasDuplicate)
        )
        tally.trash(entry.sizeBytes)
        if (wasDuplicate) tally.duplicateTrash()
        ScanState.markDirty(this)
        // A previously kept file that is now trashed must stop vouching for twins.
        duplicates.removePath(current.path)
        hashes.remove(current.path)
        bitmaps.remove(current.path)
        advance()
    }

    private fun undo() {
        // Never undo while a card is still flying: the pending keep/trash reads
        // currentIndex() when it lands, so a rewind now would apply it to the
        // wrong card.
        if (animating || undoing) return
        val last = history.removeLastOrNull()
        if (last == null) {
            updateFooter()
            return
        }
        undoing = true
        updateFooter()

        try {
            when (last) {
                is HistoryEntry.Kept -> {
                    decisions.put(keyOf(last.file), last.previous)
                    duplicates.removePath(last.file.path)
                    hashes.remove(last.file.path)
                    tally.undoKeep(last.file.sizeBytes)
                    pile = last.pile
                    setIndex(last.index)
                    undoing = false
                    reindexIfKept(last.file, last.previous)
                    show()
                }

                is HistoryEntry.Trashed -> {
                    val key = keyOf(last.file)
                    // Put the decision back before the bytes: dying in between
                    // leaves a file that is visible in Quarantine, not a file
                    // that is back on disk but permanently marked TRASH.
                    decisions.put(key, last.previous)
                    header.text = "Restoring…"
                    thread {
                        val restored = runCatching { quarantine.restore(last.quarantined) }
                            .getOrDefault(false)
                        runOnUiThread {
                            if (restored) {
                                ScanState.markDirty(this)
                                duplicates.removePath(last.file.path)
                                hashes.remove(last.file.path)
                                tally.undoTrash(last.quarantined.sizeBytes)
                                if (last.duplicate) tally.undoDuplicateTrash()
                                pile = last.pile
                                setIndex(last.index)
                                undoing = false
                                reindexIfKept(last.file, last.previous)
                                show()
                            } else {
                                runCatching {
                                    decisions.recordTrash(key, System.currentTimeMillis())
                                }
                                history.addLast(last)
                                undoing = false
                                updateFooter()
                                header.text =
                                    "Could not restore ${File(last.file.path).name}"
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            history.addLast(last)
            undoing = false
            updateFooter()
            header.text = "Could not undo"
        }
    }

    /** A keep that was revoked by trash or undo must vouch for twins again. */
    private fun reindexIfKept(file: MediaFile, previous: Decision?) {
        if (previous?.verdict != Verdict.KEEP) return
        val known = hashes[file.path]
        thread {
            val hash = known ?: FileHash.sha256(File(file.path)) ?: return@thread
            if (isStillKept(file.path)) duplicates.add(hash, file.path)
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

    // ------------------------------------------------------------------ session

    private fun endSession() {
        if (loading || undoing || animating) return
        if (tally.isEmpty) {
            finish()
            return
        }
        showSummary()
    }

    /**
     * The scoreboard. Read-only on purpose: purging stays the one red action on
     * the Quarantine screen, so the summary never becomes a second entry point.
     */
    private fun showSummary() {
        if (summaryDialog != null) return
        runCatching { player.pause() }
        clearPlayer()

        // Bytes the user could still get back: a trash undone, purged or swept
        // since it happened is not reclaimable, whatever the tally saw earlier.
        val liveTrashed = history.filterIsInstance<HistoryEntry.Trashed>()
            .filter { quarantine.storedFile(it.quarantined.id).isFile }
        val trashedBytes = liveTrashed.sumOf { it.quarantined.sizeBytes }
        val trashedCount = liveTrashed.size

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(28), dp(48), dp(28), dp(28))
            setBackgroundColor(Color.parseColor(ViewStyle.BACKGROUND))
        }

        val summaryScope = buildString {
            append("This visit · ").append(folder.label)
            sectionFilter?.let { append(" · ").append(sectionLabel(it)) }
            append(" · ").append(order.shortLabel)
        }
        content.addView(TextView(this).apply {
            text = summaryScope
            textSize = 12f
            letterSpacing = 0.08f
            setTextColor(Color.parseColor(ViewStyle.MUTED))
        })
        content.addView(TextView(this).apply {
            text = "Session done"
            textSize = 28f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(ViewStyle.TEXT))
            setPadding(0, dp(4), 0, dp(12))
        })

        // One hero number. Kept bytes are never inside a reclaimable figure.
        content.addView(TextView(this).apply {
            text = Bytes.format(trashedBytes)
            textSize = 36f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(ViewStyle.PRIMARY))
        })
        content.addView(TextView(this).apply {
            text = "reclaimable this session"
            textSize = 12f
            setTextColor(Color.parseColor(ViewStyle.MUTED))
            setPadding(0, 0, 0, dp(16))
        })

        val decidedBytes = tally.keptBytes + trashedBytes
        if (trashedCount > 0 && decidedBytes > 0) {
            val track = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                background = ViewStyle.background(ViewStyle.SURFACE_VARIANT, 4f)
            }
            val fill = View(this).apply {
                background = ViewStyle.background(ViewStyle.PRIMARY, 4f)
            }
            val kept = View(this)
            track.addView(
                fill,
                LinearLayout.LayoutParams(
                    0, dp(8), trashedBytes.toFloat() / decidedBytes
                )
            )
            track.addView(
                kept,
                LinearLayout.LayoutParams(
                    0, dp(8), tally.keptBytes.toFloat() / decidedBytes
                )
            )
            content.addView(track, block())
            content.addView(TextView(this).apply {
                text = "${Bytes.format(decidedBytes)} decided this session · " +
                    "${Bytes.format(trashedBytes)} trashed"
                textSize = 11f
                setTextColor(Color.parseColor(ViewStyle.MUTED))
                setPadding(0, dp(6), 0, dp(10))
            })
        }

        content.addView(summaryLine("Decided", count(tally.decidedCount, "file")))
        if (tally.keptCount > 0) {
            content.addView(summaryLine("Kept", "${tally.keptCount} · 90-day lease"))
        }
        if (trashedCount > 0) {
            content.addView(summaryLine("Trashed", "${trashedCount} · quarantine"))
        }
        if (tally.duplicateCount > 0) {
            content.addView(
                summaryLine(
                    "Exact copies",
                    "${count(tally.duplicateCount, "copy", "copies")} trashed"
                )
            )
        }

        content.addView(TextView(this).apply {
            text = if (trashedCount > 0) {
                "Trashed files are purged automatically ${retentionDays()} days after " +
                    "trashing — the next time you open or return to ChatSweep after " +
                    "that. They can be " +
                    "restored from Quarantine until then."
            } else {
                "Nothing was trashed this visit. Kept files are on a 90-day lease and " +
                    "will ask for review again when it runs out."
            }
            textSize = 13f
            setTextColor(Color.parseColor(ViewStyle.MUTED))
            setPadding(0, dp(20), 0, dp(16))
            setLineSpacing(dp(3).toFloat(), 1f)
        })

        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        if (trashedCount > 0) {
            actions.addView(
                ViewStyle.button(this, "Open quarantine", ViewStyle.Kind.NEUTRAL) {
                    startActivity(Intent(this@DeckActivity, QuarantineActivity::class.java))
                    summaryDialog?.dismiss()
                },
                weight(endMargin = 8)
            )
        }
        actions.addView(
            ViewStyle.button(this, "Back to X-ray", ViewStyle.Kind.PRIMARY) {
                summaryDialog?.dismiss()
            },
            weight()
        )
        content.addView(actions)

        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(ScrollView(this).apply { addView(content) })
        dialog.setCanceledOnTouchOutside(false)
        dialog.setOnDismissListener { finish() }
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.parseColor(ViewStyle.BACKGROUND)))
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setDimAmount(0f)
        }
        summaryDialog = dialog
        dialog.show()
    }

    private fun summaryLine(label: String, value: String): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, dp(8))
        }
        row.addView(TextView(this).apply {
            text = label.uppercase(Locale.US)
            textSize = 11f
            letterSpacing = 0.08f
            setTextColor(Color.parseColor(ViewStyle.MUTED))
            layoutParams = LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
            )
        })
        row.addView(TextView(this).apply {
            text = value
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(ViewStyle.TEXT))
            gravity = Gravity.END
        })
        return row
    }

    private fun count(n: Int, one: String, many: String = "${one}s"): String =
        "$n " + if (n == 1) one else many

    private fun retentionDays(): Long = Quarantine.RETENTION_MS / (24L * 60 * 60 * 1000)

    // ------------------------------------------------------------------ media

    private fun loadPoster(file: MediaFile) {
        val kind = kindOf(file.path)
        poster.setImageDrawable(null)
        poster.visibility = View.VISIBLE
        placeholder.visibility = View.GONE
        documentTile.visibility = View.GONE
        pdfPreview.visibility = View.GONE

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

            Kind.DOCUMENT -> {
                poster.visibility = View.GONE
                if (OpenActions.extension(file.path) == "pdf") {
                    pdfPreview.setImageDrawable(null)
                    pdfPreview.visibility = View.VISIBLE
                    placeholder.text = "Loading PDF…"
                    placeholder.visibility = View.VISIBLE
                    thread {
                        val bitmap = PdfRender.renderPage(File(file.path), 0)
                        runOnUiThread {
                            if (!isCurrent(file.path)) return@runOnUiThread
                            if (bitmap != null) {
                                placeholder.visibility = View.GONE
                                pdfPreview.setImageBitmap(bitmap)
                            } else {
                                pdfPreview.visibility = View.GONE
                                placeholder.visibility = View.GONE
                                documentGlyph.text = OpenActions.glyph(file.path)
                                documentName.text = File(file.path).name
                                documentTile.visibility = View.VISIBLE
                            }
                        }
                    }
                } else {
                    documentGlyph.text = OpenActions.glyph(file.path)
                    documentName.text = File(file.path).name
                    documentTile.visibility = View.VISIBLE
                }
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
        if (undoing) return
        if (currentIndex() >= currentList().size) return
        val current = currentList()[currentIndex()]
        val kind = kindOf(current.path)
        if (kind == Kind.DOCUMENT && OpenActions.extension(current.path) == "pdf") {
            openPdfViewer(current)
            return
        }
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
        if (looksLikeHugeId3(File(current.path))) {
            playerMessage.text = unplayableMessage()
            playerMessage.visibility = View.VISIBLE
            poster.visibility = View.VISIBLE
            return
        }
        preparePlayer(current)
        revealPlayer()
        player.play()
    }

    /**
     * An ID3v2 header can declare a size up to ~256 MB, and older Media3
     * allocates it while sniffing. Refuse implausible headers before the player
     * sees the file.
     */
    private fun looksLikeHugeId3(file: File): Boolean = try {
        file.inputStream().use { input ->
            val head = ByteArray(10)
            if (input.read(head) < 10) return false
            if (head[0] != 'I'.code.toByte() ||
                head[1] != 'D'.code.toByte() ||
                head[2] != '3'.code.toByte()
            ) {
                return false
            }
            val size = ((head[6].toInt() and 0x7f) shl 21) or
                ((head[7].toInt() and 0x7f) shl 14) or
                ((head[8].toInt() and 0x7f) shl 7) or
                (head[9].toInt() and 0x7f)
            size > ID3_LIMIT
        }
    } catch (e: Exception) {
        false
    }

    private fun revealPlayer() {
        playerView.visibility = View.VISIBLE
        poster.visibility = View.INVISIBLE
        placeholder.visibility = View.GONE
        documentTile.visibility = View.GONE
        pdfPreview.visibility = View.GONE
        playerMessage.visibility = View.GONE
    }

    private fun openPdfViewer(current: MediaFile) {
        if (pdfDialog != null) return
        runCatching { player.pause() }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(16))
            setBackgroundColor(Color.parseColor(ViewStyle.BACKGROUND))
        }
        content.addView(TextView(this).apply {
            text = File(current.path).name
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(ViewStyle.TEXT))
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
            setPadding(0, 0, 0, dp(10))
        })
        content.addView(
            PdfPagerView(this, File(current.path)),
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            )
        )
        content.addView(
            ViewStyle.button(this, "Close", ViewStyle.Kind.NEUTRAL) {
                pdfDialog?.dismiss()
            },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        )
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(content)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.parseColor(ViewStyle.BACKGROUND)))
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setDimAmount(0f)
        }
        dialog.setOnDismissListener {
            pdfDialog = null
            runCatching { player.pause() }
        }
        pdfDialog = dialog
        dialog.show()
    }

    private fun unplayableMessage(): String {
        val current = currentList().getOrNull(currentIndex())
        return when (current?.let { kindOf(it.path) }) {
            Kind.AUDIO -> "This phone can't play this audio."
            Kind.VIDEO -> "This phone can't play this video."
            else -> "This phone can't play this file."
        }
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
        playerView.visibility = View.GONE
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

        // The X-ray gates a cold start, but the grant can be revoked while this
        // screen is in the back stack. Re-check on return so the deck never
        // treats "unreadable" as "empty".
        val granted = Environment.isExternalStorageManager()
        when {
            !granted && !noAccess -> {
                noAccess = true
                loading = false
                showNoAccess()
            }
            granted && noAccess -> {
                noAccess = false
                loading = true
                header.text = "Scanning ${folder.label}…"
                thread { loadQueues() }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        ticker.removeCallbacks(progressTick)
        runCatching { player.pause() }
        playerView.visibility = View.GONE
        poster.visibility = View.VISIBLE
    }

    override fun onDestroy() {
        super.onDestroy()
        pdfDialog?.dismiss()
        pdfDialog = null
        ticker.removeCallbacksAndMessages(null)
        runCatching { player.release() }
        velocity?.recycle()
        velocity = null
        bitmaps.clear()
    }

    // ------------------------------------------------------------------ helpers

    /** Position in the current pile; the bar is hidden by the empty states. */
    /** 64 dp normally, taller for the two-line Undo at large font scale. */
    private fun dockMinHeight(): Int =
        if (resources.configuration.fontScale >= 1.5f) dp(84) else dp(64)

    /** Undo is a quieter control: 1 dp muted stroke at 45%, not the danger outline. */
    private fun dockUndoOutline(): GradientDrawable {
        val color = Color.parseColor(ViewStyle.MUTED)
        val faint = Color.argb(
            115, Color.red(color), Color.green(color), Color.blue(color)
        )
        return GradientDrawable().apply {
            setColor(Color.TRANSPARENT)
            setStroke(maxOf(1, dp(1)), faint)
            cornerRadius = dp(24).toFloat()
        }
    }

    private fun updatePosition() {
        val total = currentList().size
        val fraction = if (total == 0) {
            0f
        } else {
            ((currentIndex() + 1).toFloat() / total).coerceIn(0f, 1f)
        }
        positionFill.layoutParams = LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.MATCH_PARENT, fraction
        )
        positionRest.layoutParams = LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.MATCH_PARENT, 1f - fraction
        )
    }

    private fun updateFooter() {
        val reclaimable = quarantine.entries().sumOf { it.sizeBytes }
        footer.text = "${Bytes.format(reclaimable)} reclaimable in quarantine"

        // Three digits fit the stacked line; do not lie with a "99+" cap.
        undoCount.text = "${history.size}"
        undoCount.visibility = if (history.isEmpty()) View.GONE else View.VISIBLE
        val action = when (history.lastOrNull()) {
            is HistoryEntry.Kept -> "Undo keep"
            is HistoryEntry.Trashed -> "Undo trash"
            null -> "Undo"
        }
        undoButton.contentDescription =
            if (history.isEmpty()) action else "$action, ${history.size} decisions"
        val hasCard = !loading && !noAccess && currentIndex() < currentList().size
        undoButton.isEnabled = !noAccess && !animating && !undoing && history.isNotEmpty()
        undoButton.isClickable = undoButton.isEnabled
        trashButton.isEnabled = hasCard && !undoing
        keepButton.isEnabled = hasCard && !undoing
        doneButton.isEnabled = !loading && !undoing

        // A control that cannot act must not look like it can.
        trashButton.alpha = if (trashButton.isEnabled) 1f else 0.35f
        keepButton.alpha = if (keepButton.isEnabled) 1f else 0.35f
        undoButton.alpha = if (undoButton.isEnabled) 1f else 0.35f
    }

    private fun isInsideMediaRoot(path: String): Boolean {
        val root = runCatching { mediaRoot.canonicalPath }.getOrElse { mediaRoot.absolutePath }
            .trimEnd('/')
        val target = runCatching { File(path).canonicalPath }.getOrElse { path }
        return target.startsWith("$root/")
    }

    /**
     * Release builds always scan WhatsApp's real tree. Debug builds may be
     * pointed at a test tree with [EXTRA_ROOT], so device checks never touch the
     * user's media; the release build ignores the extra.
     */
    private fun resolveMediaRoot(): File {
        val override = if (isDebuggable()) intent?.getStringExtra(EXTRA_ROOT) else null
        return override?.let(::File)
            ?: WhatsAppStorage.mediaRoot(Environment.getExternalStorageDirectory())
    }

    private fun isDebuggable(): Boolean =
        (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    private enum class Kind { IMAGE, VIDEO, AUDIO, DOCUMENT, OTHER }

    private fun kindOf(path: String): Kind {
        val ext = path.substringAfterLast('.', "").lowercase(Locale.US)
        return when (ext) {
            "jpg", "jpeg", "png", "webp", "bmp", "gif", "heic", "heif", "avif" -> Kind.IMAGE
            "mp4", "3gp", "3gpp", "webm", "mkv", "avi", "m4v", "mov", "mpeg4" -> Kind.VIDEO
            "opus", "ogg", "oga", "m4a", "mp3", "aac", "wav", "amr", "flac" -> Kind.AUDIO
            else -> if (OpenActions.isDocument(path)) Kind.DOCUMENT else Kind.OTHER
        }
    }

    private fun frameOf(path: String): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            retriever.getScaledFrameAtTime(
                1_000,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                TARGET_PX,
                TARGET_PX
            )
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
        val end = if (resources.configuration.fontScale >= 1.5f) dp(8) else dp(32)
        setPadding(0, dp(8), end, dp(8))
    }

    private fun matchParent() = FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.MATCH_PARENT,
        FrameLayout.LayoutParams.MATCH_PARENT
    )

    private fun weight(weight: Float = 1f, endMargin: Int = 0) =
        LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, weight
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

    private fun stamp(epochMs: Long): String =
        SimpleDateFormat("d MMM yyyy", Locale.US).format(Date(epochMs))

    private companion object {
        const val EXTRA_FOLDER = "folder"
        const val EXTRA_SECTION = "section"
        const val EXTRA_ORDER = "order"
        const val EXTRA_ROOT = "root"
        const val MAX_ROTATION = 11f
        const val DRAG_COMMIT = 0.28f
        const val FLING_VELOCITY = 900f
        const val TAP_SLOP = 24f
        const val TAP_MS = 250L
        const val FLY_MS = 180L
        const val SPRING_MS = 160L
        const val TARGET_PX = 1080
        const val ID3_LIMIT = 1_000_000
    }
}

/**
 * Red/green drag confirmation drawn over the media. Layered strokes give a
 * soft falloff without RenderEffect (API 31+) or blur mask filters that hardware
 * canvases ignore. The view is decoration only: never clickable or focusable.
 */
private class DragGlowView(context: Context) : View(context) {

    private val outerWidth = 14f * resources.displayMetrics.density
    private val midWidth = 7f * resources.displayMetrics.density
    private val coreWidth = 2f * resources.displayMetrics.density
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
    }
    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
    }
    private val rect = RectF()
    private var glowColor = Color.TRANSPARENT

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        setWillNotDraw(false)
    }

    fun setGlowColor(color: Int) {
        if (glowColor != color) {
            glowColor = color
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        if (glowColor == Color.TRANSPARENT || width == 0 || height == 0) return
        drawBand(canvas, outerWidth, 70)
        drawBand(canvas, midWidth, 125)
        drawCore(canvas)
    }

    private fun drawBand(canvas: Canvas, strokeWidth: Float, alpha: Int) {
        val half = strokeWidth / 2f
        rect.set(half, half, width - half, height - half)
        glowPaint.strokeWidth = strokeWidth
        glowPaint.color = Color.argb(
            alpha, Color.red(glowColor), Color.green(glowColor), Color.blue(glowColor)
        )
        canvas.drawRoundRect(rect, 0f, 0f, glowPaint)
    }

    private fun drawCore(canvas: Canvas) {
        val half = coreWidth / 2f
        rect.set(half, half, width - half, height - half)
        corePaint.strokeWidth = coreWidth
        corePaint.color = glowColor
        canvas.drawRoundRect(rect, 0f, 0f, corePaint)
    }
}

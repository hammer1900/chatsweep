package com.cleansweep.whatsapp.quarantine

import android.app.Activity
import android.app.Dialog
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.cleansweep.whatsapp.Bytes
import com.cleansweep.whatsapp.FileGroup
import com.cleansweep.whatsapp.OpenActions
import com.cleansweep.whatsapp.PdfRender
import com.cleansweep.whatsapp.ScanState
import com.cleansweep.whatsapp.decisions.DecisionStore
import com.cleansweep.whatsapp.decisions.DuplicateIndex
import com.cleansweep.whatsapp.ui.Insets
import com.cleansweep.whatsapp.ui.PdfPagerView
import com.cleansweep.whatsapp.ui.Plurals
import com.cleansweep.whatsapp.ui.ViewStyle
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

/**
 * The safety net, visible. Lists what is parked, grouped by kind, lets each
 * file go back, and gives the user the two levers that free space: purge now,
 * or the automatic purge three days after trashing.
 *
 * Tap a row for a quick in-app preview (image, video/audio playback, text, or a
 * document tile) and restore from there. No Open-with: nothing leaves the app.
 */
class QuarantineActivity : Activity() {

    private lateinit var quarantine: Quarantine
    private lateinit var decisions: DecisionStore
    private lateinit var duplicates: DuplicateIndex
    private lateinit var summary: TextView
    private lateinit var notice: TextView
    private lateinit var list: LinearLayout
    private lateinit var purgeButton: Button
    private lateinit var purgeCaption: TextView
    private lateinit var restoreAllButton: Button
    private lateinit var selfTestResult: TextView
    private var purgedOnOpen = 0
    private var previewDialog: Dialog? = null
    private var previewPlayer: ExoPlayer? = null

    private enum class PreviewKind { IMAGE, VIDEO, AUDIO, DOCUMENT, OTHER }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            setRecentsScreenshotEnabled(false)
        }

        val externalRoot = getExternalFilesDir(null)
        if (externalRoot == null) {
            finish()
            return
        }
        quarantine = Quarantine(File(externalRoot, "quarantine")).ensure()
        decisions = DecisionStore.shared(File(filesDir, "decisions.tsv"))
        duplicates = DuplicateIndex.shared(File(filesDir, "kept-hashes.tsv"))
        purgedOnOpen = quarantine.purgeExpired(System.currentTimeMillis())
        if (purgedOnOpen > 0) ScanState.markDirty(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(24), dp(24), dp(8))
            setBackgroundColor(Color.parseColor(ViewStyle.BACKGROUND))
        }
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        body.addView(TextView(this).apply {
            text = "Quarantine"
            textSize = 30f
            setTextColor(Color.parseColor(ViewStyle.TEXT))
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        })

        summary = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.parseColor(ViewStyle.MUTED))
            setPadding(0, dp(8), 0, 0)
        }
        body.addView(summary)

        body.addView(TextView(this).apply {
            text = "Gone from WhatsApp, still on the phone. Deleted for good the next " +
                "time you open or return to ChatSweep after 3 days."
            textSize = 12f
            setTextColor(Color.parseColor(ViewStyle.MUTED))
            setPadding(0, dp(6), 0, dp(14))
        })

        notice = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor(ViewStyle.PRIMARY))
            setPadding(0, 0, 0, dp(8))
            visibility = TextView.GONE
        }
        body.addView(notice)

        restoreAllButton = ViewStyle.button(this, "Restore everything", ViewStyle.Kind.NEUTRAL) {
            var n = 0
            for (entry in quarantine.entries()) {
                if (restoreEntry(entry)) n++
            }
            render()
            showNotice(
                if (n == 1) "Restored. It is back in New." else "$n files restored. They are back in New."
            )
        }
        body.addView(restoreAllButton, block())

        selfTestResult = TextView(this).apply {
            textSize = 11f
            typeface = android.graphics.Typeface.MONOSPACE
            setTextColor(Color.parseColor(ViewStyle.MUTED))
            setPadding(0, dp(12), 0, 0)
        }

        if (isDebuggable() && !intent.getBooleanExtra(EXTRA_DEMO, false)) {
            body.addView(ViewStyle.button(this, "Self-test (own files only)", ViewStyle.Kind.NEUTRAL) {
                selfTest()
            }, block())
            body.addView(selfTestResult)
        }

        list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(8), 0, dp(8))
        }
        body.addView(list)
        root.addView(
            ScrollView(this).apply { addView(body) },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        purgeButton = ViewStyle.button(this, "Nothing to delete", ViewStyle.Kind.DANGER) {
            confirmPurge()
        }.apply { isEnabled = false }
        purgeCaption = TextView(this).apply {
            textSize = 11f
            setTextColor(Color.parseColor(ViewStyle.MUTED))
            setPadding(0, dp(6), 0, 0)
        }
        val dock = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(12), 0, 0)
        }
        dock.addView(purgeButton, block())
        dock.addView(purgeCaption)
        root.addView(dock)

        Insets.edgeToEdge(this, root)
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    override fun onDestroy() {
        previewDialog?.dismiss()
        previewDialog = null
        previewPlayer?.release()
        previewPlayer = null
        super.onDestroy()
    }

    private fun render() {
        renderSummary()
        list.removeAllViews()

        val now = System.currentTimeMillis()
        val entries = existingEntries()
        if (entries.isEmpty()) {
            list.addView(TextView(this).apply {
                text = "Empty. Nothing is waiting to be restored or purged."
                textSize = 13f
                setTextColor(Color.parseColor(ViewStyle.MUTED))
            })
            return
        }

        val grouped = entries.groupBy { OpenActions.group(it.originalPath) }
        FileGroup.entries.forEach { group ->
            val items = grouped[group]?.sortedByDescending { it.movedAt } ?: return@forEach
            if (items.isEmpty()) return@forEach
            list.addView(TextView(this).apply {
                text = "${group.label.uppercase(Locale.US)} · ${Plurals.files(items.size)} · " +
                    Bytes.format(items.sumOf { it.sizeBytes })
                textSize = 11f
                letterSpacing = 0.08f
                setTextColor(Color.parseColor(ViewStyle.MUTED))
                setPadding(0, dp(14), 0, dp(2))
            })
            items.forEach { entry -> addEntryRow(entry, now) }
        }
    }

    private fun addEntryRow(entry: QuarantinedFile, now: Long) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(8))
            isClickable = true
            setOnClickListener { showPreview(entry) }
        }

        val kind = previewKind(entry.originalPath)
        val frame = FrameLayout(this).apply {
            background = ViewStyle.background(ViewStyle.SURFACE_VARIANT, 8f)
        }
        val thumb = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        frame.addView(thumb, matchParent())
        val badge = TextView(this).apply {
            text = OpenActions.glyph(entry.originalPath)
            textSize = 11f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(ViewStyle.PRIMARY))
            gravity = Gravity.CENTER
        }
        frame.addView(badge, matchParent())
        row.addView(
            frame,
            LinearLayout.LayoutParams(dp(56), dp(56))
        )
        val isPdf = kind == PreviewKind.DOCUMENT &&
            OpenActions.extension(entry.originalPath) == "pdf"
        if (kind == PreviewKind.IMAGE || kind == PreviewKind.VIDEO || isPdf) {
            val stored = quarantine.storedFile(entry.id)
            thread {
                val bitmap = when {
                    kind == PreviewKind.IMAGE -> decodeSampled(stored.absolutePath, THUMB_PX)
                    kind == PreviewKind.VIDEO -> frameOf(stored.absolutePath, THUMB_PX)
                    else -> PdfRender.renderPage(stored, 0, THUMB_PX)
                }
                if (bitmap != null) {
                    runOnUiThread {
                        if (!isDestroyed) {
                            thumb.setImageBitmap(bitmap)
                            badge.visibility = View.GONE
                        }
                    }
                }
            }
        }

        val labels = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
            ).apply { marginStart = dp(12) }
        }
        labels.addView(TextView(this).apply {
            text = entry.originalPath.substringAfterLast('/')
            textSize = 15f
            setTextColor(Color.parseColor(ViewStyle.TEXT))
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
        })
        labels.addView(TextView(this).apply {
            text = "${daysLeftText(entry, now)} · ${Bytes.format(entry.sizeBytes)} · " +
                "trashed ${stamp(entry.movedAt)}"
            textSize = 11f
            setTextColor(Color.parseColor(ViewStyle.MUTED))
            setPadding(0, dp(2), 0, 0)
        })
        labels.addView(TextView(this).apply {
            text = "Tap to preview"
            textSize = 11f
            setTextColor(Color.parseColor(ViewStyle.PRIMARY))
            setPadding(0, dp(2), 0, 0)
        })
        row.addView(labels)
        list.addView(row, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ))
    }

    private fun showPreview(entry: QuarantinedFile) {
        if (previewDialog != null) return
        val stored = quarantine.storedFile(entry.id)
        if (!stored.isFile) {
            render()
            showNotice("Could not preview; the file is missing")
            return
        }
        val now = System.currentTimeMillis()
        val kind = previewKind(entry.originalPath)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor(ViewStyle.BACKGROUND))
        }
        content.addView(TextView(this).apply {
            text = entry.originalPath.substringAfterLast('/')
            textSize = 18f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(ViewStyle.TEXT))
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
        })
        content.addView(TextView(this).apply {
            text = "${daysLeftText(entry, now)} · ${Bytes.format(entry.sizeBytes)} · " +
                "trashed ${stamp(entry.movedAt)}"
            textSize = 11f
            setTextColor(Color.parseColor(ViewStyle.MUTED))
            setPadding(0, dp(4), 0, dp(12))
        })

        val stage = FrameLayout(this).apply {
            background = ViewStyle.background(ViewStyle.SURFACE, 12f)
        }
        content.addView(
            stage,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        val dialog = Dialog(this)
        var player: ExoPlayer? = null

        when (kind) {
            PreviewKind.IMAGE -> {
                val image = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
                stage.addView(image, matchParent())
                val loading = TextView(this).apply {
                    text = "Loading preview…"
                    textSize = 12f
                    gravity = Gravity.CENTER
                    setTextColor(Color.parseColor(ViewStyle.MUTED))
                }
                stage.addView(loading, matchParent())
                thread {
                    val bitmap = decodeSampled(stored.absolutePath, PREVIEW_PX)
                    runOnUiThread {
                        runCatching {
                            if (dialog.isShowing) {
                                loading.visibility = View.GONE
                                if (bitmap != null) image.setImageBitmap(bitmap)
                                else loading.text = "No preview"
                            }
                        }
                    }
                }
            }

            PreviewKind.VIDEO, PreviewKind.AUDIO -> {
                val exo = ExoPlayer.Builder(this)
                    .setRenderersFactory(DefaultRenderersFactory(this).setEnableDecoderFallback(true))
                    .build()
                player = exo
                val message = TextView(this).apply {
                    text = "This phone can't play this file."
                    textSize = 13f
                    gravity = Gravity.CENTER
                    setTextColor(Color.parseColor(ViewStyle.WARNING))
                    visibility = View.GONE
                }
                exo.addListener(object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        runOnUiThread {
                            message.visibility = View.VISIBLE
                            if (kind == PreviewKind.VIDEO) stage.getChildAt(0)?.visibility = View.INVISIBLE
                        }
                    }
                })
                if (kind == PreviewKind.VIDEO) {
                    val playerView = PlayerView(this).apply {
                        useController = false
                        setKeepContentOnPlayerReset(false)
                        this.player = exo
                    }
                    stage.addView(playerView, matchParent())
                } else {
                    val glyph = TextView(this).apply {
                        text = OpenActions.glyph(entry.originalPath).ifEmpty { "AUDIO" }
                        textSize = 42f
                        typeface = android.graphics.Typeface.DEFAULT_BOLD
                        gravity = Gravity.CENTER
                        setTextColor(Color.parseColor(ViewStyle.PRIMARY))
                    }
                    stage.addView(glyph, matchParent())
                }
                stage.addView(message, matchParent())
                exo.setMediaItem(MediaItem.fromUri(Uri.fromFile(stored)))
                exo.prepare()
                exo.playWhenReady = true
            }

            PreviewKind.DOCUMENT, PreviewKind.OTHER -> {
                val ext = OpenActions.extension(entry.originalPath)
                val textPreview = if (ext == "txt" || ext == "csv") readTextPreview(stored) else null
                if (ext == "pdf") {
                    stage.addView(PdfPagerView(this, stored), matchParent())
                } else if (textPreview != null) {
                    stage.addView(
                        ScrollView(this).apply {
                            setPadding(dp(12), dp(12), dp(12), dp(12))
                            addView(TextView(this@QuarantineActivity).apply {
                                text = textPreview
                                textSize = 12f
                                typeface = android.graphics.Typeface.MONOSPACE
                                setTextColor(Color.parseColor(ViewStyle.TEXT))
                            })
                        },
                        matchParent()
                    )
                } else {
                    val glyph = TextView(this).apply {
                        text = OpenActions.glyph(entry.originalPath)
                        textSize = 44f
                        typeface = android.graphics.Typeface.DEFAULT_BOLD
                        gravity = Gravity.CENTER
                        setTextColor(Color.parseColor(ViewStyle.PRIMARY))
                    }
                    stage.addView(glyph, matchParent())
                }
            }
        }

        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(12), 0, 0)
        }
        buttons.addView(
            ViewStyle.button(this, "Restore", ViewStyle.Kind.PRIMARY) {
                val ok = restoreEntry(entry)
                dialog.dismiss()
                render()
                showNotice(
                    if (ok) "Restored. It is back in New."
                    else "Could not restore; the file is missing"
                )
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { marginEnd = dp(8) }
        )
        buttons.addView(
            ViewStyle.button(this, "Close", ViewStyle.Kind.NEUTRAL) {
                dialog.dismiss()
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        content.addView(buttons)

        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(content)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.parseColor(ViewStyle.BACKGROUND)))
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setDimAmount(0f)
        }
        dialog.window?.let { window ->
            WindowCompat.setDecorFitsSystemWindows(window, false)
            ViewCompat.setOnApplyWindowInsetsListener(content) { view, insets ->
                val bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() or
                        WindowInsetsCompat.Type.displayCutout()
                )
                val density = view.resources.displayMetrics.density
                view.setPadding(
                    bars.left + (20 * density).toInt(),
                    bars.top + (20 * density).toInt(),
                    bars.right + (20 * density).toInt(),
                    bars.bottom + (16 * density).toInt()
                )
                insets
            }
            ViewCompat.requestApplyInsets(content)
        }
        previewPlayer = player
        dialog.setOnDismissListener {
            runCatching { previewPlayer?.release() }
            previewPlayer = null
            previewDialog = null
        }
        previewDialog = dialog
        dialog.show()
    }

    private fun previewKind(path: String): PreviewKind = when (OpenActions.group(path)) {
        FileGroup.IMAGES -> PreviewKind.IMAGE
        FileGroup.VIDEOS -> PreviewKind.VIDEO
        FileGroup.AUDIO -> PreviewKind.AUDIO
        FileGroup.DOCUMENTS -> PreviewKind.DOCUMENT
        FileGroup.OTHER -> PreviewKind.OTHER
    }

    private fun decodeSampled(path: String, targetPx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= targetPx ||
            bounds.outHeight / (sample * 2) >= targetPx
        ) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return runCatching { BitmapFactory.decodeFile(path, options) }.getOrNull()
    }

    private fun frameOf(path: String, px: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            retriever.getScaledFrameAtTime(
                1_000,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                px,
                px
            )
        } catch (e: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun readTextPreview(file: File): String? = runCatching {
        file.bufferedReader().use { reader ->
            val buffer = CharArray(4000)
            val count = reader.read(buffer)
            if (count <= 0) null else String(buffer, 0, count)
        }
    }.getOrNull()

    /** Journal rows whose bytes are still there; a missing file frees nothing. */
    private fun existingEntries() =
        quarantine.entries().filter { quarantine.storedFile(it.id).isFile }

    /** Move one entry back and forget its decision. */
    private fun restoreEntry(entry: QuarantinedFile): Boolean {
        val ok = quarantine.restore(entry)
        if (ok) {
            decisions.forgetByPath(entry.originalPath)
            duplicates.removePath(entry.originalPath)
            ScanState.markDirty(this)
        }
        return ok
    }

    private fun daysLeftText(entry: QuarantinedFile, now: Long): String {
        val days = Quarantine.daysLeft(entry, now)
        return when {
            days <= 0 -> "Deletes next time you open or return to ChatSweep"
            days == 1L -> "1 day left"
            else -> "$days days left"
        }
    }

    private fun showNotice(text: String) {
        notice.text = text
        notice.visibility = TextView.VISIBLE
    }

    private fun confirmPurge() {
        val entries = existingEntries()
        val orphans = quarantine.orphans()
        val count = entries.size + orphans.size
        if (count == 0) {
            showNotice("Nothing to delete")
            return
        }
        val bytes = entries.sumOf { it.sizeBytes } + orphans.sumOf { it.length() }
        val message = if (count == 1) {
            "This file is deleted for good now, even if it still has days left. " +
                "${Bytes.format(bytes)} is reclaimable. This is the only " +
                "irreversible action you start on your media."
        } else {
            "All ${Plurals.files(count)} are deleted for good now, even if they " +
                "still have days left. ${Bytes.format(bytes)} is reclaimable. " +
                "This is the only irreversible action you start on your media."
        }

        android.app.AlertDialog.Builder(this)
            .setTitle("Delete ${Plurals.files(count)} for good?")
            .setMessage(message)
            .setPositiveButton("Delete") { _, _ ->
                val result = quarantine.purgeAllResult()
                if (result.count > 0) ScanState.markDirty(this)
                render()
                showNotice("Freed ${Bytes.format(result.bytes)}.")
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun renderSummary() {
        val entries = existingEntries()
        val bytes = entries.sumOf { it.sizeBytes }
        val orphans = quarantine.orphans().size
        val deletable = entries.size + orphans

        summary.text = buildString {
            append("${Plurals.files(entries.size)} · ${Bytes.format(bytes)} reclaimable · ")
            append("purged $RETENTION_DAYS days after trashing")
            if (purgedOnOpen > 0) append(" · $purgedOnOpen expired purged on open")
            if (orphans > 0) append(" · $orphans unclaimed")
        }

        purgeButton.isEnabled = deletable > 0
        purgeButton.text = if (deletable == 0) {
            "Nothing to delete"
        } else {
            "Delete ${Plurals.files(deletable)} for good"
        }
        if (deletable == 0) {
            purgeButton.background = ViewStyle.outline("#3A4245")
            purgeButton.setTextColor(Color.parseColor(ViewStyle.MUTED))
        } else {
            purgeButton.background = ViewStyle.background(ViewStyle.DANGER)
            purgeButton.setTextColor(Color.WHITE)
        }
        purgeCaption.text = if (deletable == 0) {
            ""
        } else {
            "${Bytes.format(bytes)} reclaimable · cannot be undone"
        }
        restoreAllButton.isEnabled = entries.isNotEmpty()
    }

    /** Proves the move/restore round trip on our own files, never user data. */
    private fun selfTest() {
        selfTestResult.text = "running…"
        thread {
            val dir = File(cacheDir, "selftest").apply { mkdirs() }
            val test = Quarantine(File(cacheDir, "selftest-quarantine")).ensure()
            test.purgeAll()
            val stamp = System.currentTimeMillis()
            val sources = (1..5).map { i ->
                File(dir, "selftest-$stamp-$i.bin").apply {
                    writeBytes(ByteArray(i * 1024) { (it % 251).toByte() })
                }
            }
            val sizes = sources.associateWith { it.length() }
            val now = System.currentTimeMillis()

            val pairs = sources.map { it to test.moveIn(it, now) }

            val movedFive = pairs.all { (src, entry) ->
                entry != null &&
                    !src.exists() &&
                    test.storedFile(entry.id).length() == sizes.getValue(src)
            }
            val restoredFive = pairs.all { (src, entry) ->
                entry != null &&
                    test.restore(entry) &&
                    src.isFile &&
                    src.length() == sizes.getValue(src)
            }

            val purgedSource = File(dir, "selftest-purge-$stamp.bin").apply { writeBytes(ByteArray(2048)) }
            val purgedEntry = test.moveIn(purgedSource, now)
            val purgedOne = purgedEntry != null &&
                test.purgeAll() == 1 &&
                !test.storedFile(purgedEntry.id).exists()

            val journalEmpty = test.entries().isEmpty()
            sources.forEach { it.delete() }
            purgedSource.delete()
            test.purgeAll()

            val pass = movedFive && restoredFive && purgedOne && journalEmpty
            val line = "self-test ${if (pass) "PASS" else "FAIL"}\n" +
                "movedFive=$movedFive restoredFive=$restoredFive " +
                "purgedOne=$purgedOne journalEmpty=$journalEmpty"

            runOnUiThread {
                selfTestResult.text = line
                render()
            }
        }
    }

    private fun isDebuggable(): Boolean =
        (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    private fun block() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply { bottomMargin = dp(10) }

    private fun matchParent() = FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.MATCH_PARENT,
        FrameLayout.LayoutParams.MATCH_PARENT
    )

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    /** Year included only when it differs from now, so an old entry is not "9 Dec". */
    private fun stamp(epochMs: Long): String {
        val then = java.util.Calendar.getInstance().apply { timeInMillis = epochMs }
        val now = java.util.Calendar.getInstance()
        val pattern = if (then.get(java.util.Calendar.YEAR) == now.get(java.util.Calendar.YEAR)) {
            "d MMM HH:mm"
        } else {
            "d MMM yyyy"
        }
        return SimpleDateFormat(pattern, Locale.US).format(Date(epochMs))
    }

    private companion object {
        /** Single source of truth lives in [Quarantine.RETENTION_MS]. */
        val RETENTION_DAYS: Long = Quarantine.RETENTION_MS / (24L * 60 * 60 * 1000)
        const val EXTRA_DEMO = "demo"
        const val THUMB_PX = 160
        const val PREVIEW_PX = 1080
    }
}

package com.cleansweep.whatsapp

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.PersistableBundle
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cleansweep.whatsapp.deck.DeckActivity
import com.cleansweep.whatsapp.diagnostics.CrashNote
import com.cleansweep.whatsapp.diagnostics.CrashReport
import com.cleansweep.whatsapp.diagnostics.Feedback
import com.cleansweep.whatsapp.quarantine.QuarantineActivity
import com.cleansweep.whatsapp.settings.HowItWorksActivity
import com.cleansweep.whatsapp.settings.SettingsActivity
import com.cleansweep.whatsapp.ui.ChatSweepTheme
import com.cleansweep.whatsapp.ui.Plurals
import com.cleansweep.whatsapp.ui.StateBlock
import com.cleansweep.whatsapp.ui.StateCopy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * Gate 3: the X-ray. Ranks WhatsApp's media folders by apparent size and shows
 * the Root / Sent / Private split when a row is tapped. Read-only for media:
 * the only thing it can clear is WhatsApp's regenerable cache, after a
 * confirmation.
 */
class XrayActivity : ComponentActivity() {

    /** Bumped on every resume so the screen can re-read the All Files Access grant. */
    private var permissionEpoch by mutableStateOf(0)

    /** Bumped after the first resume so returning re-counts instead of showing stale totals. */
    private var resumeEpoch by mutableStateOf(0)
    private var resumedOnce = false

    override fun onResume() {
        super.onResume()
        permissionEpoch++
        if (resumedOnce) resumeEpoch++ else resumedOnce = true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val crashDir = File(filesDir, "no_backup")
        val prefs = getSharedPreferences("diagnostics", MODE_PRIVATE)
        val seen = prefs.getLong("seen_crash", 0L)
        val crash = if (savedInstanceState == null) {
            CrashNote.read(crashDir)?.takeIf { it.timestamp > seen }
        } else {
            null
        }
        val mediaRoot = resolveMediaRoot()
        val rootOverride = if (isDebuggable()) intent?.getStringExtra(EXTRA_ROOT) else null
        setContent {
            ChatSweepTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    XrayScreen(
                        mediaRoot = mediaRoot,
                        rootOverride = rootOverride,
                        permissionEpoch = permissionEpoch,
                        resumeEpoch = resumeEpoch,
                        onOpenSettings = {
                            val app = Intent(
                                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                Uri.parse("package:$packageName")
                            )
                            runCatching { startActivity(app) }.onFailure {
                                runCatching {
                                    startActivity(
                                        Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                                    )
                                }
                            }
                        },
                        crash = crash,
                        onCrashHandled = { timestamp ->
                            CrashNote.clear(crashDir)
                            prefs.edit().putLong("seen_crash", timestamp).apply()
                        }
                    )
                }
            }
        }
    }

    /**
     * Release builds always scan WhatsApp's tree. Debug builds may be pointed at
     * a demo tree with [EXTRA_ROOT], so store screenshots never show real data.
     */
    private fun resolveMediaRoot(): File {
        val override = if (isDebuggable()) intent?.getStringExtra(EXTRA_ROOT) else null
        return override?.let(::File)
            ?: WhatsAppStorage.mediaRoot(Environment.getExternalStorageDirectory())
    }

    private fun isDebuggable(): Boolean =
        (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    private companion object {
        const val EXTRA_ROOT = "root"
    }
}

private data class ReviewScope(val folder: MediaFolder, val section: Section?)

private fun sectionUiLabel(section: Section): String = when (section) {
    Section.ROOT -> "Received"
    Section.SENT -> "Sent"
    Section.PRIVATE -> "Private"
}

@Composable
private fun XrayScreen(
    mediaRoot: File,
    rootOverride: String?,
    permissionEpoch: Int,
    resumeEpoch: Int,
    onOpenSettings: () -> Unit,
    crash: CrashReport?,
    onCrashHandled: (Long) -> Unit
) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(Environment.isExternalStorageManager()) }
    var totals by remember { mutableStateOf<List<FolderTotal>?>(null) }
    var expanded by remember { mutableStateOf<MediaFolder?>(null) }
    var refresh by remember { mutableStateOf(0) }
    var scanning by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var pendingClear by remember { mutableStateOf<FolderTotal?>(null) }
    var clearing by remember { mutableStateOf<MediaFolder?>(null) }
    var report by remember { mutableStateOf(crash) }
    val scope = rememberCoroutineScope()
    val prefs = remember(context) { context.getSharedPreferences("session", Context.MODE_PRIVATE) }
    var lastOrder by remember { mutableStateOf(ReviewOrder.parse(prefs.getString("order", null))) }
    var chosenOrder by remember { mutableStateOf(lastOrder) }
    var reviewScope by remember { mutableStateOf<ReviewScope?>(null) }

    // First run: hold the scan and the permission gate until "How it works" is
    // done. A warm process (or a rotation behind the activity) must not launch
    // it twice, hence the saveable request flag.
    var onboardingDone by remember { mutableStateOf(HowItWorksActivity.seen(context)) }
    var onboardingRequested by rememberSaveable { mutableStateOf(false) }
    val onboarding = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        HowItWorksActivity.markSeen(context)
        onboardingDone = true
    }

    LaunchedEffect(Unit) {
        if (!onboardingDone && !onboardingRequested) {
            onboardingRequested = true
            onboarding.launch(HowItWorksActivity.intent(context))
        }
    }

    // Coming back from system Settings must re-read the grant; otherwise the
    // screen keeps showing the stale state until the user taps "re-check".
    LaunchedEffect(permissionEpoch) {
        val now = Environment.isExternalStorageManager()
        if (now != granted) granted = now
    }

    LaunchedEffect(granted, refresh, onboardingDone, resumeEpoch) {
        if (!onboardingDone) return@LaunchedEffect
        // A grant can be revoked between returning from HowItWorks/Settings and
        // this effect running; never scan on a stale permission state.
        if (!Environment.isExternalStorageManager()) {
            granted = false
            scanning = false
            return@LaunchedEffect
        }
        if (!granted) {
            totals = null
            scanning = false
            return@LaunchedEffect
        }
        scanning = true
        failed = false
        val job = coroutineContext[Job]
        val deadline = SystemClock.elapsedRealtime() + SCAN_TIMEOUT_MS
        val result = withContext(Dispatchers.IO) {
            try {
                Result.success(
                    WhatsAppScanner(mediaRoot).scanAll {
                        if (job?.isActive != true) throw CancellationException("cancelled")
                        if (SystemClock.elapsedRealtime() > deadline) {
                            throw IllegalStateException("scan timed out")
                        }
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
        scanning = false
        result.fold(
            onSuccess = {
                totals = it
                failed = false
            },
            onFailure = { failed = true }
        )
    }

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Text("X-ray", fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Text(
            "Where WhatsApp's storage goes. Tap a folder for the split. Media is read-only.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        report?.let { current ->
            Spacer(Modifier.height(14.dp))
            CrashBanner(current) {
                onCrashHandled(current.timestamp)
                report = null
            }
        }
        Spacer(Modifier.height(18.dp))

        if (!onboardingDone) {
            Text(
                "How it works is open.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@Column
        }

        if (!granted) {
            StateBlock(
                title = "All Files Access",
                body = StateCopy.PERMISSION,
                actionLabel = "Open settings",
                onAction = onOpenSettings
            )
            TextButton(onClick = { granted = Environment.isExternalStorageManager() }) {
                Text("I granted it, re-check")
            }
            return@Column
        }

        if (!mediaRoot.isDirectory) {
            StateBlock(
                title = "No WhatsApp media",
                body = StateCopy.NOT_FOUND
            )
            return@Column
        }

        val list = totals
        if (list == null) {
            if (failed) {
                StateBlock(
                    title = "Could not read",
                    body = StateCopy.ERROR,
                    actionLabel = "Retry",
                    onAction = { failed = false; refresh++ }
                )
            } else {
                StateBlock(title = StateCopy.LOADING, body = "Counting WhatsApp's folders.")
            }
            return@Column
        }

        val totalBytes = list.sumOf { it.bytes }
        val totalFiles = list.sumOf { it.files }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${Bytes.format(totalBytes)} in ${Plurals.files(totalFiles)}",
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
        }
        if (failed && !scanning) {
            Text(
                "Couldn't refresh",
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        val largeFont = LocalDensity.current.fontScale >= 1.5f
        if (largeFont) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                XrayLink("settings", endPadding = 0) {
                    context.startActivity(Intent(context, SettingsActivity::class.java))
                }
                XrayLink("quarantine", endPadding = 0) {
                    context.startActivity(Intent(context, QuarantineActivity::class.java))
                }
                XrayLink(
                    if (scanning) "refreshing…" else "rescan",
                    enabled = !scanning,
                    endPadding = 0
                ) { refresh++ }
            }
        } else {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(end = 20.dp),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End
            ) {
                XrayLink("settings", endPadding = 20) {
                    context.startActivity(Intent(context, SettingsActivity::class.java))
                }
                XrayLink("quarantine", endPadding = 20) {
                    context.startActivity(Intent(context, QuarantineActivity::class.java))
                }
                XrayLink(
                    if (scanning) "refreshing…" else "rescan",
                    enabled = !scanning,
                    endPadding = 0
                ) { refresh++ }
            }
        }
        Spacer(Modifier.height(20.dp))

        // Known folders rank by size; Other sits last because there is nothing
        // to review in it, and leading with it would look like a bug.
        list.sortedWith(
            compareBy<FolderTotal> { it.folder == MediaFolder.OTHER }
                .thenByDescending { it.bytes }
        ).forEach { t ->
            FolderRow(
                total = t,
                overall = totalBytes,
                expanded = expanded == t.folder,
                isClearing = clearing == t.folder,
                onToggle = { expanded = if (expanded == t.folder) null else t.folder },
                onReview = { section ->
                    reviewScope = ReviewScope(t.folder, section)
                    chosenOrder = lastOrder
                },
                onClear = { pendingClear = t }
            )
            Spacer(Modifier.height(16.dp))
        }

        Spacer(Modifier.height(8.dp))
        Text(
            "Counted from disk, not from WhatsApp's database. Per-chat numbers are " +
                "impossible without root.",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    val target = pendingClear
    if (target != null) {
        AlertDialog(
            onDismissRequest = { pendingClear = null },
            title = { Text("Clear ${target.folder.label.lowercase(Locale.US)}?") },
            text = {
                Text(
                    "${Bytes.format(target.bytes)} across ${Plurals.files(target.files)}. " +
                        "WhatsApp recreates this cache when it needs it. " +
                        "This cannot be undone."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingClear = null
                    clearing = target.folder
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            if (target.folder.isCache && target.folder.dirName.isNotEmpty()) {
                                CacheCleaner.clear(
                                    File(mediaRoot, target.folder.dirName)
                                )
                            }
                        }
                        clearing = null
                        refresh++
                    }
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingClear = null }) { Text("Cancel") }
            }
        )
    }

    val pendingReview = reviewScope
    if (pendingReview != null) {
        val sectionSuffix = pendingReview.section?.let { " · ${sectionUiLabel(it)}" } ?: ""
        AlertDialog(
            onDismissRequest = { reviewScope = null },
            title = { Text("Review ${pendingReview.folder.label}$sectionSuffix") },
            text = {
                Column {
                    Text(
                        "Order this session",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    ReviewOrder.entries.forEach { option ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { chosenOrder = option },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = chosenOrder == option,
                                onClick = { chosenOrder = option }
                            )
                            Text(
                                option.label,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    prefs.edit().putString("order", chosenOrder.name).apply()
                    lastOrder = chosenOrder
                    val current = pendingReview
                    reviewScope = null
                    val deck = Intent(context, DeckActivity::class.java)
                        .putExtra("folder", current.folder.name)
                        .putExtra("order", chosenOrder.name)
                    current.section?.let { deck.putExtra("section", it.name) }
                    rootOverride?.let { deck.putExtra("root", it) }
                    context.startActivity(deck)
                }) { Text("Review") }
            },
            dismissButton = {
                TextButton(onClick = { reviewScope = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun FolderRow(
    total: FolderTotal,
    overall: Long,
    expanded: Boolean,
    isClearing: Boolean,
    onToggle: () -> Unit,
    onReview: (Section?) -> Unit,
    onClear: () -> Unit
) {
    val context = LocalContext.current
    val share = if (overall == 0L) 0f else (total.bytes.toFloat() / overall)

    Column(Modifier.fillMaxWidth().clickable { onToggle() }) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(total.folder.label, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text(Bytes.format(total.bytes), fontFamily = FontFamily.Monospace, fontSize = 14.sp)
        }
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .background(
                    MaterialTheme.colorScheme.surfaceVariant,
                    RoundedCornerShape(5.dp)
                )
        ) {
            Box(
                Modifier
                    .fillMaxWidth(share.coerceIn(0f, 1f))
                    .height(10.dp)
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(5.dp))
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(
            buildString {
                append(percent(share))
                append(" · ")
                append(Plurals.files(total.files))
                if (total.folder.isCache) append(" · cache")
            },
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (expanded) {
            Spacer(Modifier.height(8.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant,
                        RoundedCornerShape(8.dp)
                    )
                    .padding(12.dp)
            ) {
                when {
                    total.folder.isReviewable -> {
                        if (!total.folder.isNestedPerChat) {
                            if (total.bytesIn(Section.ROOT) > 0) {
                                SectionActionRow(
                                    "Received",
                                    total.bytesIn(Section.ROOT)
                                ) { onReview(Section.ROOT) }
                            }
                            if (total.bytesIn(Section.SENT) > 0) {
                                SectionActionRow(
                                    "Sent",
                                    total.bytesIn(Section.SENT)
                                ) { onReview(Section.SENT) }
                            }
                            if (total.bytesIn(Section.PRIVATE) > 0) {
                                SectionActionRow(
                                    "Private",
                                    total.bytesIn(Section.PRIVATE)
                                ) { onReview(Section.PRIVATE) }
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                        Button(onClick = { onReview(null) }) {
                            Text("Review all ${total.folder.label}")
                        }
                    }

                    total.folder.isCache -> {
                        Text(
                            "Cache. WhatsApp recreates it on demand, so there is nothing " +
                                "to review one by one. Clearing it cannot be undone.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = onClear, enabled = !isClearing) {
                            Text(
                                if (isClearing) "Clearing…" else "Clear ${Bytes.format(total.bytes)}"
                            )
                        }
                    }

                    else -> {
                        Text(
                            "Not a folder ChatSweep can review. Counted so the total is honest.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (total.detail.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            total.detail.forEach { (name, bytes) ->
                                SectionLine(name, bytes)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun XrayLink(
    label: String,
    enabled: Boolean = true,
    endPadding: Int,
    onClick: () -> Unit
) {
    Text(
        label,
        fontSize = 12.sp,
        color = if (enabled) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = Modifier
            .clickable(enabled = enabled, onClick = onClick)
            .padding(end = endPadding.dp, top = 16.dp, bottom = 16.dp)
    )
}

@Composable
private fun SectionActionRow(label: String, bytes: Long, onReview: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onReview)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 12.sp)
            Text(
                Bytes.format(bytes),
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            "Review",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 10.dp)
        )
    }
}

@Composable
private fun SectionLine(label: String, bytes: Long) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Text(Bytes.format(bytes), fontSize = 12.sp, fontFamily = FontFamily.Monospace)
    }
}

private const val SCAN_TIMEOUT_MS = 60_000L

private fun percent(share: Float): String =
    String.format(Locale.US, "%.1f%%", share * 100)

@Composable
private fun CrashBanner(report: CrashReport, onDone: () -> Unit) {
    val context = LocalContext.current
    var failed by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Text("ChatSweep closed unexpectedly last time.", fontWeight = FontWeight.Bold)
        Text(
            "The note has class names and stack frames only — no filenames or media.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
        Row(Modifier.padding(top = 4.dp)) {
            TextButton(onClick = {
                val launched = runCatching {
                    context.startActivity(
                        Feedback.mailIntent("ChatSweep crash report", report.text)
                    )
                }.isSuccess
                if (launched) onDone() else failed = true
            }) { Text("Send details") }

            TextButton(onClick = {
                val clipboard = context.getSystemService(ClipboardManager::class.java)
                val clip = ClipData.newPlainText("ChatSweep crash report", report.text)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    clip.description.extras = PersistableBundle().apply {
                        putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                    }
                }
                clipboard.setPrimaryClip(clip)
                onDone()
            }) { Text("Copy") }

            TextButton(onClick = onDone) { Text("Dismiss") }
        }
        if (failed) {
            Text(
                "No email app found. Use Copy.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

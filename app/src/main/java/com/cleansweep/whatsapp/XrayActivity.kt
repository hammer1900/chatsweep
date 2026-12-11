package com.cleansweep.whatsapp

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.PersistableBundle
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cleansweep.whatsapp.deck.DeckActivity
import com.cleansweep.whatsapp.diagnostics.CrashNote
import com.cleansweep.whatsapp.diagnostics.CrashReport
import com.cleansweep.whatsapp.diagnostics.Feedback
import com.cleansweep.whatsapp.quarantine.Quarantine
import com.cleansweep.whatsapp.quarantine.QuarantineActivity
import com.cleansweep.whatsapp.settings.HowItWorksActivity
import com.cleansweep.whatsapp.settings.SettingsActivity
import com.cleansweep.whatsapp.ui.ChatSweepTheme
import com.cleansweep.whatsapp.ui.Plurals
import com.cleansweep.whatsapp.ui.StateBlock
import com.cleansweep.whatsapp.ui.StateCopy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.concurrent.thread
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

    override fun onResume() {
        super.onResume()
        permissionEpoch++

        // "Deleted the next time ChatSweep opens" must also hold when Android
        // kept the process alive: repeat the launch sweep on foreground entry.
        val quarantineDir = getExternalFilesDir(null)
        if (quarantineDir != null) {
            thread(name = "quarantine-sweep") {
                runCatching {
                    Quarantine(File(quarantineDir, "quarantine"))
                        .purgeExpired(System.currentTimeMillis())
                }
            }
        }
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

@Composable
private fun XrayScreen(
    mediaRoot: File,
    rootOverride: String?,
    permissionEpoch: Int,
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

    LaunchedEffect(granted, refresh, onboardingDone) {
        if (!onboardingDone) return@LaunchedEffect
        if (!granted) {
            totals = null
            return@LaunchedEffect
        }
        scanning = true
        failed = false
        val result = withContext(Dispatchers.IO) {
            runCatching { WhatsAppScanner(mediaRoot).scanAll() }
        }
        totals = result.getOrNull()
        failed = result.isFailure
        scanning = false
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

        if (failed) {
            StateBlock(
                title = "Could not read",
                body = StateCopy.ERROR,
                actionLabel = "Retry",
                onAction = { failed = false; refresh++ }
            )
            return@Column
        }

        val list = totals
        if (list == null) {
            StateBlock(title = StateCopy.LOADING, body = "Counting WhatsApp's folders.")
            return@Column
        }

        val totalBytes = list.sumOf { it.bytes }
        val totalFiles = list.sumOf { it.files }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (scanning) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "scanning…",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Text(
                    "${Bytes.format(totalBytes)} in ${Plurals.files(totalFiles)}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .padding(end = 20.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End
        ) {
            Text(
                "settings",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clickable {
                        context.startActivity(Intent(context, SettingsActivity::class.java))
                    }
                    .padding(end = 20.dp, top = 16.dp, bottom = 16.dp)
            )
            Text(
                "quarantine",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clickable {
                        context.startActivity(
                            Intent(context, QuarantineActivity::class.java)
                        )
                    }
                    .padding(end = 20.dp, top = 16.dp, bottom = 16.dp)
            )
            Text(
                if (scanning) "scanning…" else "rescan",
                fontSize = 12.sp,
                color = if (scanning) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.primary
                },
                modifier = Modifier
                    .clickable(enabled = !scanning) { refresh++ }
                    .padding(top = 16.dp, bottom = 16.dp)
            )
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
                onReview = {
                    val deck = Intent(context, DeckActivity::class.java)
                        .putExtra("folder", t.folder.name)
                    rootOverride?.let { deck.putExtra("root", it) }
                    context.startActivity(deck)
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
}

@Composable
private fun FolderRow(
    total: FolderTotal,
    overall: Long,
    expanded: Boolean,
    isClearing: Boolean,
    onToggle: () -> Unit,
    onReview: () -> Unit,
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
                        SectionLine("Received", total.bytesIn(Section.ROOT))
                        SectionLine("Sent", total.bytesIn(Section.SENT))
                        SectionLine("Private", total.bytesIn(Section.PRIVATE))
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = onReview) {
                            Text("Review ${total.folder.label}")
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
private fun SectionLine(label: String, bytes: Long) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Text(Bytes.format(bytes), fontSize = 12.sp, fontFamily = FontFamily.Monospace)
    }
}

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

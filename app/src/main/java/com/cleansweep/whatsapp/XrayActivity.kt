package com.cleansweep.whatsapp

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cleansweep.whatsapp.deck.DeckActivity
import com.cleansweep.whatsapp.quarantine.QuarantineActivity
import com.cleansweep.whatsapp.ui.ChatSweepTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Gate 3: the X-ray. Ranks WhatsApp's media folders by apparent size and shows
 * the Root / Sent / Private split when a row is tapped. Read-only on purpose:
 * nothing on this screen can delete a file.
 */
class XrayActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ChatSweepTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    XrayScreen(
                        onOpenSettings = {
                            startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                    Uri.parse("package:$packageName")
                                )
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun XrayScreen(onOpenSettings: () -> Unit) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(Environment.isExternalStorageManager()) }
    var totals by remember { mutableStateOf<List<FolderTotal>?>(null) }
    var expanded by remember { mutableStateOf<MediaFolder?>(null) }
    var refresh by remember { mutableStateOf(0) }

    LaunchedEffect(granted, refresh) {
        if (!granted) {
            totals = null
            return@LaunchedEffect
        }
        totals = withContext(Dispatchers.IO) {
            WhatsAppScanner(
                WhatsAppStorage.mediaRoot(Environment.getExternalStorageDirectory())
            ).scanAll()
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Text("X-ray", fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Text(
            "Where WhatsApp's storage goes. Tap a folder for the split. Read-only.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(18.dp))

        if (!granted) {
            Text(
                "All Files Access is required to read Android/media.",
                fontSize = 14.sp
            )
            Spacer(Modifier.height(10.dp))
            Button(onClick = onOpenSettings) { Text("Open settings") }
            Spacer(Modifier.height(10.dp))
            Button(onClick = { granted = Environment.isExternalStorageManager() }) {
                Text("I granted it, re-check")
            }
            return@Column
        }

        val list = totals
        if (list == null) {
            Text("Scanning…", fontFamily = FontFamily.Monospace, fontSize = 13.sp)
            return@Column
        }

        val totalBytes = list.sumOf { it.bytes }
        val totalFiles = list.sumOf { it.files }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${sizeText(totalBytes)} in ${"%,d".format(totalFiles)} files",
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End
        ) {
            Text(
                "quarantine",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(end = 20.dp)
                    .clickable {
                        context.startActivity(
                            Intent(context, QuarantineActivity::class.java)
                        )
                    }
            )
            Text(
                "rescan",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable { refresh++ }
            )
        }
        Spacer(Modifier.height(20.dp))

        list.sortedByDescending { it.bytes }.forEach { t ->
            FolderRow(t, totalBytes, expanded == t.folder) {
                expanded = if (expanded == t.folder) null else t.folder
            }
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
}

@Composable
private fun FolderRow(
    total: FolderTotal,
    overall: Long,
    expanded: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val share = if (overall == 0L) 0f else (total.bytes.toFloat() / overall)

    Column(Modifier.fillMaxWidth().clickable { onClick() }) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(total.folder.label, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text(sizeText(total.bytes), fontFamily = FontFamily.Monospace, fontSize = 14.sp)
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
            "${percent(share)} · ${"%,d".format(total.files)} files",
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
                SectionLine("Received", total.bytesIn(Section.ROOT))
                SectionLine("Sent", total.bytesIn(Section.SENT))
                SectionLine("Private", total.bytesIn(Section.PRIVATE))
                Spacer(Modifier.height(10.dp))
                Button(onClick = {
                    context.startActivity(
                        Intent(context, DeckActivity::class.java)
                            .putExtra("folder", total.folder.name)
                    )
                }) {
                    Text("Review ${total.folder.label}")
                }
            }
        }
    }
}

@Composable
private fun SectionLine(label: String, bytes: Long) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Text(sizeText(bytes), fontSize = 12.sp, fontFamily = FontFamily.Monospace)
    }
}

private fun percent(share: Float): String =
    String.format(Locale.US, "%.1f%%", share * 100)

private fun sizeText(bytes: Long): String = when {
    bytes >= 1L shl 30 -> String.format(Locale.US, "%.2f GB", bytes / 1073741824.0)
    bytes >= 1L shl 20 -> String.format(Locale.US, "%.1f MB", bytes / 1048576.0)
    bytes >= 1L shl 10 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> "$bytes B"
}

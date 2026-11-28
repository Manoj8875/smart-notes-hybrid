@file:OptIn(PublicPreviewAPI::class) // InferenceMode is a public-preview API

package com.manoj.smartnotes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.type.PublicPreviewAPI
import com.manoj.smartnotes.data.Note
import com.manoj.smartnotes.ui.theme.SmartNotesColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Root composable: gradient brand header (same as the web topbar), then
 * either the note list or the editor, driven by [NotesUiState.screen].
 */
@Composable
fun SmartNotesRoot(state: NotesUiState, viewModel: NotesViewModel) {
    Surface(modifier = Modifier.fillMaxSize(), color = SmartNotesColors.Bg) {
        Column(modifier = Modifier.fillMaxSize()) {
            BrandHeader()
            when (state.screen) {
                Screen.LIST -> NoteListScreen(state, viewModel)
                Screen.EDITOR -> EditorScreen(state, viewModel)
            }
        }
    }
}

@Composable
private fun BrandHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SmartNotesColors.HeaderGradient)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Text("✦", color = Color.White, fontSize = 24.sp)
        }
        Column {
            Text(
                "Smart Notes",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "Hybrid AI notes — on-device first, cloud when needed",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 13.sp,
            )
        }
    }
}

/**
 * The live on-device status pill. Tap it to re-check (and to retry a failed
 * model download).
 */
@Composable
fun StatusPill(status: DeviceStatusUi, onClick: () -> Unit) {
    val (dotColor, text) = when (status) {
        DeviceStatusUi.Checking ->
            SmartNotesColors.Amber to "Checking on-device AI…"

        DeviceStatusUi.Ready ->
            Color(0xFF34D399) to "Gemini Nano on-device: ready"

        DeviceStatusUi.Downloadable ->
            SmartNotesColors.Amber to "Gemini Nano: model download starting…"

        is DeviceStatusUi.Downloading ->
            SmartNotesColors.Amber to
                if (status.percent != null) "Gemini Nano: downloading model… ${status.percent}%"
                else "Gemini Nano: downloading model…"

        DeviceStatusUi.Unavailable ->
            Color(0xFF93C5FD) to "On-device AI not offered by this phone — hybrid will use cloud"

        DeviceStatusUi.DownloadFailed ->
            SmartNotesColors.Danger to "On-device model download failed — tap to retry"

        DeviceStatusUi.Unknown ->
            Color(0xFF93C5FD) to "On-device status unknown — hybrid will decide per request"
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(SmartNotesColors.Card)
            .border(1.dp, SmartNotesColors.Line, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(text, fontSize = 13.sp, color = SmartNotesColors.Ink)
    }
}

// ── Note list ────────────────────────────────────────────────────────────────

@Composable
private fun NoteListScreen(state: NotesUiState, viewModel: NotesViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        StatusPill(state.deviceStatus) { viewModel.refreshOnDeviceStatus() }

        Button(
            onClick = { viewModel.newNote() },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
        ) {
            Text("＋ New note", fontWeight = FontWeight.SemiBold)
        }

        if (state.notes.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SmartNotesColors.Card),
                shape = RoundedCornerShape(14.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("No notes yet", fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Tap “New note” to write your first one — meeting notes, a long " +
                            "email, study material, anything. The AI can summarize it, pull " +
                            "out action items, rewrite it clearly, or answer questions about it.",
                        color = SmartNotesColors.Muted,
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.notes, key = { it.id }) { note ->
                    NoteItem(note) { viewModel.openEditor(note.id) }
                }
            }
        }

        ModeSelector(
            mode = state.mode,
            onModeChange = { viewModel.setMode(it) },
        )
    }
}

@Composable
private fun NoteItem(note: Note, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFBFBFE)),
        shape = RoundedCornerShape(10.dp),
        border = CardDefaults.outlinedCardBorder(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                note.title.ifBlank { "Untitled" },
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                note.body.take(60) + if (note.body.length > 60) "…" else "",
                fontSize = 12.5.sp,
                color = SmartNotesColors.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault())
                    .format(Date(note.updated)),
                fontSize = 11.5.sp,
                color = SmartNotesColors.Muted,
            )
        }
    }
}

// ── Engine mode selector ─────────────────────────────────────────────────────

data class ModeOption(
    val mode: InferenceMode,
    val title: String,
    val subtitle: String,
)

val MODE_OPTIONS = listOf(
    ModeOption(
        InferenceMode.PREFER_ON_DEVICE,
        "Hybrid — device first, cloud fallback",
        "Uses Gemini Nano on this phone when available, cloud Gemini otherwise",
    ),
    ModeOption(
        InferenceMode.ONLY_ON_DEVICE,
        "On-device only (private, offline)",
        "Your note never leaves this phone — needs a device with Gemini Nano",
    ),
    ModeOption(
        InferenceMode.ONLY_IN_CLOUD,
        "Cloud only (most capable)",
        "Always uses cloud Gemini",
    ),
)

/** Full mode selector with explanations — mirrors the web sidebar footer. */
@Composable
fun ModeSelector(mode: InferenceMode, onModeChange: (InferenceMode) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = SmartNotesColors.Card),
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                "AI ENGINE MODE",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
                color = SmartNotesColors.Muted,
            )
            Spacer(Modifier.height(6.dp))
            MODE_OPTIONS.forEach { option ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onModeChange(option.mode) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = mode == option.mode,
                        onClick = { onModeChange(option.mode) },
                    )
                    Column(modifier = Modifier.padding(end = 4.dp)) {
                        Text(option.title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(
                            option.subtitle,
                            fontSize = 12.5.sp,
                            color = SmartNotesColors.Muted,
                            lineHeight = 17.sp,
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Every answer shows which engine produced it — look for the badge under your note.",
                fontSize = 12.5.sp,
                color = SmartNotesColors.Muted,
                lineHeight = 17.sp,
            )
        }
    }
}

/** Compact mode switch for the editor screen (Material 3 segmented buttons). */
@Composable
fun ModeChips(mode: InferenceMode, onModeChange: (InferenceMode) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ModeChip("Hybrid", mode == InferenceMode.PREFER_ON_DEVICE) {
            onModeChange(InferenceMode.PREFER_ON_DEVICE)
        }
        ModeChip("On-device only", mode == InferenceMode.ONLY_ON_DEVICE) {
            onModeChange(InferenceMode.ONLY_ON_DEVICE)
        }
        ModeChip("Cloud only", mode == InferenceMode.ONLY_IN_CLOUD) {
            onModeChange(InferenceMode.ONLY_IN_CLOUD)
        }
    }
}

@Composable
private fun ModeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) SmartNotesColors.Accent else SmartNotesColors.Card)
            .border(
                1.dp,
                if (selected) SmartNotesColors.Accent else SmartNotesColors.Line,
                RoundedCornerShape(999.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(
            label,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) Color.White else SmartNotesColors.Ink,
        )
    }
}

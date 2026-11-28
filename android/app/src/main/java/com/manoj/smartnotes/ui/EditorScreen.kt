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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.ai.type.PublicPreviewAPI
import com.manoj.smartnotes.ai.AiAction
import com.manoj.smartnotes.ui.theme.SmartNotesColors
import java.text.NumberFormat

/**
 * The editor: title + body (auto-saved on every keystroke, like the web app),
 * Save/Delete, the AI action bar, the Ask row, and the result card whose
 * badge names the engine that answered — on-device Gemini Nano or cloud
 * Gemini — read from the response's inferenceSource.
 */
@Composable
fun EditorScreen(state: NotesUiState, viewModel: NotesViewModel) {
    var askText by rememberSaveable(state.selectedId) { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Back + status
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "← All notes",
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = SmartNotesColors.Accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { viewModel.backToList() }
                    .padding(horizontal = 4.dp, vertical = 6.dp),
            )
        }
        StatusPill(state.deviceStatus) { viewModel.refreshOnDeviceStatus() }

        // Title — borderless, like the web editor
        TextField(
            value = state.editorTitle,
            onValueChange = { viewModel.onTitleChange(it) },
            placeholder = {
                Text("Note title", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            },
            textStyle = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
        )

        // Body
        OutlinedTextField(
            value = state.editorBody,
            onValueChange = { viewModel.onBodyChange(it) },
            placeholder = {
                Text("Write or paste your note here… meeting notes, a long email, study material, anything.")
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp),
            textStyle = TextStyle(fontSize = 15.sp, lineHeight = 23.sp),
            shape = RoundedCornerShape(10.dp),
        )

        // Save / Delete
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = { viewModel.saveNow() },
                shape = RoundedCornerShape(10.dp),
            ) { Text("Save") }
            OutlinedButton(
                onClick = { viewModel.deleteSelected() },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = SmartNotesColors.Danger
                ),
            ) { Text("Delete") }
            if (state.justSaved) {
                Text(
                    "Saved ✓",
                    color = SmartNotesColors.Device,
                    fontSize = 13.sp,
                )
            }
        }

        // Engine mode (compact)
        ModeChips(state.mode) { viewModel.setMode(it) }

        // AI actions
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AiButton("✦ Summarize") { viewModel.runAi(AiAction.SUMMARIZE) }
            AiButton("☑ Action items") { viewModel.runAi(AiAction.ACTIONS) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AiButton("✎ Rewrite clearly") { viewModel.runAi(AiAction.REWRITE) }
        }

        // Ask
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = askText,
                onValueChange = { askText = it },
                placeholder = { Text("Ask anything about this note…") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                textStyle = TextStyle(fontSize = 14.sp),
            )
            AiButton("Ask ✦") { viewModel.runAi(AiAction.ASK, askText) }
        }

        // Result / error
        when (val ai = state.ai) {
            AiUiState.Hidden -> Unit
            is AiUiState.Loading -> ResultCardLoading(ai.engineLabel)
            is AiUiState.Success -> ResultCardSuccess(ai)
        }
        state.error?.let { message ->
            ErrorCard(message) { viewModel.dismissError() }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            "Built with Firebase AI Logic hybrid inference — Gemini Nano on-device via the " +
                "ML Kit Prompt API (AICore), cloud Gemini as fallback. Notes are stored only " +
                "on this phone; in on-device mode your text never leaves the device.",
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
            color = SmartNotesColors.Muted,
        )
    }
}

@Composable
private fun AiButton(label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color(0xFFEEF0FE),
            contentColor = SmartNotesColors.AccentDark,
        ),
    ) {
        Text(label, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
    }
}

@Composable
private fun ResultCardLoading(engineLabel: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFCFCFE)),
        shape = RoundedCornerShape(14.dp),
        border = CardDefaults.outlinedCardBorder(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Badge(text = "Thinking…", bg = SmartNotesColors.WaitBg, fg = SmartNotesColors.WaitInk)
                CircularProgressIndicator(
                    modifier = Modifier.height(18.dp),
                    strokeWidth = 2.dp,
                    color = SmartNotesColors.Accent,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "Asking the $engineLabel engine…",
                color = SmartNotesColors.Muted,
                fontSize = 14.5.sp,
            )
        }
    }
}

@Composable
private fun ResultCardSuccess(ai: AiUiState.Success) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFCFCFE)),
        shape = RoundedCornerShape(14.dp),
        border = CardDefaults.outlinedCardBorder(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (ai.onDevice) {
                    Badge(
                        text = "📱 Answered ON-DEVICE — Gemini Nano",
                        bg = SmartNotesColors.DeviceBg,
                        fg = SmartNotesColors.Device,
                    )
                } else {
                    Badge(
                        text = "☁️ Answered in the CLOUD — Gemini",
                        bg = SmartNotesColors.CloudBg,
                        fg = SmartNotesColors.Cloud,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            val ms = NumberFormat.getInstance().format(ai.elapsedMs)
            Text(
                if (ai.onDevice) "$ms ms · private · works offline" else "$ms ms",
                fontSize = 12.5.sp,
                color = SmartNotesColors.Muted,
            )
            Spacer(Modifier.height(10.dp))
            RenderedAnswer(ai.text)
        }
    }
}

/**
 * Minimal, safe rendering of model output — the same rules as the web app:
 * "- "/"• " lines become bullets, "[ ]"/"[x]" lines become checkboxes,
 * blank lines become breathing room. No markdown engine, nothing to inject.
 */
@Composable
private fun RenderedAnswer(text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        text.split("\n").forEach { raw ->
            val line = raw.trim()
            when {
                line.isEmpty() -> Spacer(Modifier.height(8.dp))
                line.startsWith("- ") || line.startsWith("• ") ->
                    Text("• ${line.drop(2)}", fontSize = 15.sp, lineHeight = 24.sp)

                line.startsWith("[ ] ") ->
                    Text("☐ ${line.drop(4)}", fontSize = 15.sp, lineHeight = 24.sp)

                line.startsWith("[x] ", ignoreCase = true) ->
                    Text("☑ ${line.drop(4)}", fontSize = 15.sp, lineHeight = 24.sp)

                else -> Text(line, fontSize = 15.sp, lineHeight = 24.sp)
            }
        }
    }
}

@Composable
private fun Badge(text: String, bg: Color, fg: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = fg)
    }
}

@Composable
private fun ErrorCard(message: String, onDismiss: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(SmartNotesColors.DangerBg)
            .border(1.dp, SmartNotesColors.DangerLine, RoundedCornerShape(10.dp))
            .clickable(onClick = onDismiss)
            .padding(14.dp),
    ) {
        Text(message, color = SmartNotesColors.Danger, fontSize = 14.sp, lineHeight = 20.sp)
    }
}

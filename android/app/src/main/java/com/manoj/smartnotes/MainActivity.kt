package com.manoj.smartnotes

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.manoj.smartnotes.ui.NotesViewModel
import com.manoj.smartnotes.ui.SmartNotesRoot
import com.manoj.smartnotes.ui.theme.SmartNotesTheme

/** Single-activity Compose host. All state lives in [NotesViewModel]. */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SmartNotesTheme {
                val viewModel: NotesViewModel = viewModel()
                val state by viewModel.uiState.collectAsState()
                SmartNotesRoot(state = state, viewModel = viewModel)
            }
        }
    }
}

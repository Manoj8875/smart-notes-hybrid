@file:OptIn(PublicPreviewAPI::class) // InferenceMode is a public-preview API

package com.manoj.smartnotes.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.InferenceSource
import com.google.firebase.ai.DownloadStatus
import com.google.firebase.ai.OnDeviceModelStatus
import com.manoj.smartnotes.ai.AiAction
import com.manoj.smartnotes.ai.HybridAiService
import com.manoj.smartnotes.ai.friendlyAiError
import com.manoj.smartnotes.data.Note
import com.manoj.smartnotes.data.NotesStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Screen { LIST, EDITOR }

/** What the status pill shows about Gemini Nano on this device. */
sealed interface DeviceStatusUi {
    data object Checking : DeviceStatusUi
    data object Ready : DeviceStatusUi
    data object Downloadable : DeviceStatusUi
    data class Downloading(val percent: Int?) : DeviceStatusUi
    data object Unavailable : DeviceStatusUi
    data object DownloadFailed : DeviceStatusUi
    data object Unknown : DeviceStatusUi
}

/** State of the AI result card under the editor. */
sealed interface AiUiState {
    data object Hidden : AiUiState
    data class Loading(val engineLabel: String) : AiUiState
    data class Success(
        val text: String,
        val onDevice: Boolean,
        val elapsedMs: Long,
    ) : AiUiState
}

data class NotesUiState(
    val notes: List<Note> = emptyList(),
    val selectedId: String? = null,
    val screen: Screen = Screen.LIST,
    val editorTitle: String = "",
    val editorBody: String = "",
    val mode: InferenceMode = InferenceMode.PREFER_ON_DEVICE,
    val deviceStatus: DeviceStatusUi = DeviceStatusUi.Checking,
    val ai: AiUiState = AiUiState.Hidden,
    val error: String? = null,
    val justSaved: Boolean = false,
)

/**
 * Owns all UI state and business logic; the Compose screens are pure
 * renderings of [uiState]. Notes persist to the on-device JSON store on
 * every edit (like the web app's auto-save), and every AI action runs
 * through [HybridAiService].
 */
class NotesViewModel(app: Application) : AndroidViewModel(app) {

    private val store = NotesStore(app.applicationContext)

    private val _uiState = MutableStateFlow(NotesUiState())
    val uiState: StateFlow<NotesUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) { store.load() }
            _uiState.update {
                it.copy(
                    notes = loaded,
                    selectedId = loaded.firstOrNull()?.id,
                )
            }
        }
        refreshOnDeviceStatus()
    }

    // ── Notes CRUD ───────────────────────────────────────────────────────────

    fun openEditor(id: String) {
        val note = _uiState.value.notes.find { it.id == id } ?: return
        _uiState.update {
            it.copy(
                selectedId = id,
                screen = Screen.EDITOR,
                editorTitle = note.title,
                editorBody = note.body,
                ai = AiUiState.Hidden,
                error = null,
            )
        }
    }

    fun backToList() {
        _uiState.update { it.copy(screen = Screen.LIST, ai = AiUiState.Hidden, error = null) }
    }

    fun newNote() {
        val note = Note(
            id = "n" + System.currentTimeMillis(),
            title = "",
            body = "",
            updated = System.currentTimeMillis(),
        )
        _uiState.update {
            it.copy(
                notes = listOf(note) + it.notes,
                selectedId = note.id,
                screen = Screen.EDITOR,
                editorTitle = "",
                editorBody = "",
                ai = AiUiState.Hidden,
                error = null,
            )
        }
        persist()
    }

    fun onTitleChange(value: String) {
        _uiState.update { it.copy(editorTitle = value) }
        persistFromEditor()
    }

    fun onBodyChange(value: String) {
        _uiState.update { it.copy(editorBody = value) }
        persistFromEditor()
    }

    /** Explicit Save button: persists and flashes "Saved ✓", like the web app. */
    fun saveNow() {
        persistFromEditor()
        _uiState.update { it.copy(justSaved = true) }
        viewModelScope.launch {
            delay(1500)
            _uiState.update { it.copy(justSaved = false) }
        }
    }

    fun deleteSelected() {
        val id = _uiState.value.selectedId ?: return
        val remaining = _uiState.value.notes.filterNot { it.id == id }
        _uiState.update {
            it.copy(
                notes = remaining,
                selectedId = remaining.firstOrNull()?.id,
                screen = Screen.LIST,
                ai = AiUiState.Hidden,
                error = null,
            )
        }
        persist()
    }

    private fun persistFromEditor() {
        val s = _uiState.value
        val id = s.selectedId ?: return
        _uiState.update { state ->
            state.copy(
                notes = state.notes.map { n ->
                    if (n.id == id) n.copy(
                        title = s.editorTitle,
                        body = s.editorBody,
                        updated = System.currentTimeMillis(),
                    ) else n
                }
            )
        }
        persist()
    }

    private fun persist() {
        val snapshot = _uiState.value.notes
        viewModelScope.launch { withContext(Dispatchers.IO) { store.save(snapshot) } }
    }

    // ── Engine mode ──────────────────────────────────────────────────────────

    fun setMode(mode: InferenceMode) {
        _uiState.update { it.copy(mode = mode) }
    }

    // ── On-device status pill ────────────────────────────────────────────────

    /**
     * Check Gemini Nano availability; if the model is downloadable, start the
     * download immediately (the Firebase docs recommend downloading early in
     * the app lifecycle) and stream progress into the pill.
     */
    fun refreshOnDeviceStatus() {
        viewModelScope.launch {
            try {
                when (HybridAiService.checkOnDeviceStatus()) {
                    OnDeviceModelStatus.AVAILABLE ->
                        _uiState.update { it.copy(deviceStatus = DeviceStatusUi.Ready) }

                    OnDeviceModelStatus.UNAVAILABLE ->
                        _uiState.update { it.copy(deviceStatus = DeviceStatusUi.Unavailable) }

                    OnDeviceModelStatus.DOWNLOADING ->
                        _uiState.update { it.copy(deviceStatus = DeviceStatusUi.Downloading(null)) }

                    OnDeviceModelStatus.DOWNLOADABLE -> {
                        _uiState.update { it.copy(deviceStatus = DeviceStatusUi.Downloading(0)) }
                        var totalBytes = -1L
                        HybridAiService.downloadOnDeviceModel().collect { status ->
                            when (status) {
                                is DownloadStatus.DownloadStarted -> {
                                    totalBytes = status.bytesToDownload
                                    _uiState.update {
                                        it.copy(deviceStatus = DeviceStatusUi.Downloading(0))
                                    }
                                }
                                is DownloadStatus.DownloadInProgress -> {
                                    val pct = if (totalBytes > 0) {
                                        (status.totalBytesDownloaded * 100 / totalBytes).toInt()
                                    } else null
                                    _uiState.update {
                                        it.copy(deviceStatus = DeviceStatusUi.Downloading(pct))
                                    }
                                }
                                is DownloadStatus.DownloadCompleted ->
                                    _uiState.update { it.copy(deviceStatus = DeviceStatusUi.Ready) }

                                is DownloadStatus.DownloadFailed ->
                                    _uiState.update {
                                        it.copy(deviceStatus = DeviceStatusUi.DownloadFailed)
                                    }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(deviceStatus = DeviceStatusUi.Unknown) }
            }
        }
    }

    // ── AI actions ───────────────────────────────────────────────────────────

    fun runAi(action: AiAction, question: String? = null) {
        val s = _uiState.value
        val noteText = s.editorBody.trim()
        if (noteText.isEmpty()) {
            _uiState.update { it.copy(error = "Write or paste a note first, then ask the AI.") }
            return
        }
        if (action == AiAction.ASK && question.isNullOrBlank()) {
            _uiState.update { it.copy(error = "Type a question about the note first.") }
            return
        }
        val mode = s.mode
        val engineLabel = when (mode) {
            InferenceMode.ONLY_IN_CLOUD -> "cloud"
            InferenceMode.ONLY_ON_DEVICE -> "on-device"
            else -> "hybrid"
        }
        _uiState.update {
            it.copy(error = null, ai = AiUiState.Loading(engineLabel))
        }
        viewModelScope.launch {
            val started = System.nanoTime()
            try {
                val answer = HybridAiService.run(
                    mode = mode,
                    prompt = HybridAiService.promptFor(action, noteText, question),
                )
                val elapsedMs = (System.nanoTime() - started) / 1_000_000
                if (answer.text.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            ai = AiUiState.Hidden,
                            error = "The model returned an empty answer. Try again, or switch the engine mode.",
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            ai = AiUiState.Success(
                                text = answer.text,
                                onDevice = answer.source == InferenceSource.ON_DEVICE,
                                elapsedMs = elapsedMs,
                            )
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(ai = AiUiState.Hidden, error = friendlyAiError(e, mode))
                }
            }
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(error = null) }
    }
}

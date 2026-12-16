package upca.example.cloudpad.ui.screens.noteEdit

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import upca.example.cloudpad.repositories.NoteRepository
import upca.example.cloudpad.repositories.ResultWrapper
import javax.inject.Inject

enum class AutoSaveStatus {
    IDLE,
    SAVING,
    SAVED,
    ERROR
}

data class NoteEditorUiState(
    val noteId: String = "",
    val title: String = "",
    val content: String = "",
    val saveStatus: AutoSaveStatus = AutoSaveStatus.IDLE,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class NoteEditorViewModel @Inject constructor(
    private val noteRepository: NoteRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(NoteEditorUiState())
    val uiState: StateFlow<NoteEditorUiState> = _uiState.asStateFlow()

    private var autoSaveJob: Job? = null

    fun initializeNote(noteId: String?) {
        if (noteId == null || noteId == "new" || noteId.isEmpty()) {
            val newId = noteRepository.generateNoteId() ?: return
            _uiState.update {
                it.copy(
                    noteId = newId,
                    title = "",
                    content = "",
                    saveStatus = AutoSaveStatus.IDLE
                )
            }
        } else {
            _uiState.update { it.copy(noteId = noteId) }
            noteRepository.fetchNote(noteId).onEach { resultWrapper ->
                when (resultWrapper) {
                    is ResultWrapper.Loading -> {
                        _uiState.update { it.copy(isLoading = true) }
                    }
                    is ResultWrapper.Success -> {
                        val note = resultWrapper.data
                        if (note != null) {
                            _uiState.update {
                                it.copy(
                                    title = note.title,
                                    content = note.content,
                                    isLoading = false,
                                    saveStatus = AutoSaveStatus.SAVED
                                )
                            }
                        } else {
                            _uiState.update { it.copy(isLoading = false) }
                        }
                    }
                    is ResultWrapper.Error -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = resultWrapper.message
                            )
                        }
                    }
                }
            }.launchIn(viewModelScope)
        }
    }

    fun onTitleChange(newTitle: String) {
        _uiState.update { it.copy(title = newTitle) }
        triggerAutoSave()
    }

    fun onContentChange(newContent: String) {
        _uiState.update { it.copy(content = newContent) }
        triggerAutoSave()
    }

    private fun triggerAutoSave() {
        val currentNoteId = _uiState.value.noteId
        val title = _uiState.value.title
        val content = _uiState.value.content

        if (currentNoteId.isBlank() || (title.isBlank() && content.isBlank())) {
            return
        }

        _uiState.update { it.copy(saveStatus = AutoSaveStatus.SAVING) }

        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(500)

            noteRepository.saveNote(currentNoteId, title, content).collect { resultWrapper ->
                when (resultWrapper) {
                    is ResultWrapper.Loading -> {
                        _uiState.update { it.copy(saveStatus = AutoSaveStatus.SAVING) }
                    }
                    is ResultWrapper.Success -> {
                        Log.d("CloudPad", "Nota $currentNoteId guardada automaticamente.")
                        _uiState.update { it.copy(saveStatus = AutoSaveStatus.SAVED) }
                    }
                    is ResultWrapper.Error -> {
                        Log.e("CloudPad", "Erro ao guardar nota: ${resultWrapper.message}")
                        _uiState.update {
                            it.copy(
                                saveStatus = AutoSaveStatus.ERROR,
                                errorMessage = resultWrapper.message
                            )
                        }
                    }
                }
            }
        }
    }
}

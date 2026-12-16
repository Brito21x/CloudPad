package upca.example.cloudpad.ui.screens.noteList

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import upca.example.cloudpad.models.Note
import upca.example.cloudpad.repositories.AuthRepository
import upca.example.cloudpad.repositories.NoteRepository
import upca.example.cloudpad.repositories.ResultWrapper
import javax.inject.Inject

data class NotesListUiState(
    val notes: List<Note> = emptyList(),
    val showFavoritesOnly: Boolean = false,
    val isLoading: Boolean = false,
    val userEmail: String? = null,
    val error: String? = null
)

@HiltViewModel
class NoteListViewModel @Inject constructor(
    private val noteRepository: NoteRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(NotesListUiState())
    val uiState: StateFlow<NotesListUiState> = _uiState.asStateFlow()

    private var localNotesJob: Job? = null

    init {
        _uiState.update { it.copy(userEmail = authRepository.currentUserEmail()) }
        observeLocalCache()
        syncRemoteNotes()
    }

    private fun observeLocalCache() {
        localNotesJob?.cancel()
        localNotesJob = noteRepository
            .observeLocalNotes(_uiState.value.showFavoritesOnly)
            .onEach { localNotes ->
                _uiState.update { it.copy(notes = localNotes) }
            }
            .launchIn(viewModelScope)
    }

    private fun syncRemoteNotes() {
        noteRepository.fetchNotes().onEach { resultWrapper ->
            when (resultWrapper) {
                is ResultWrapper.Loading -> {
                    _uiState.update { it.copy(isLoading = true) }
                }
                is ResultWrapper.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = null
                        )
                    }
                }
                is ResultWrapper.Error -> {
                    Log.w("CloudPad", "Erro ao carregar notas: ${resultWrapper.message}")
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = resultWrapper.message
                        )
                    }
                }
            }
        }.launchIn(viewModelScope)
    }

    fun toggleFavoritesFilter() {
        _uiState.update { it.copy(showFavoritesOnly = !it.showFavoritesOnly) }
        observeLocalCache()
    }

    fun toggleFavorite(note: Note) {
        noteRepository.toggleFavorite(note.id, !note.isFavorite).onEach { resultWrapper ->
            if (resultWrapper is ResultWrapper.Error) {
                _uiState.update { it.copy(error = resultWrapper.message) }
            }
        }.launchIn(viewModelScope)
    }

    fun deleteNote(noteId: String) {
        noteRepository.deleteNote(noteId).onEach { resultWrapper ->
            if (resultWrapper is ResultWrapper.Error) {
                _uiState.update { it.copy(error = resultWrapper.message) }
            }
        }.launchIn(viewModelScope)
    }

    fun signOut(onSignedOut: () -> Unit) {
        authRepository.signOut()
        onSignedOut()
    }
}

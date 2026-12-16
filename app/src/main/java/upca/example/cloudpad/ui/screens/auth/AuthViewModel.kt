package upca.example.cloudpad.ui.screens.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import upca.example.cloudpad.repositories.AuthRepository
import upca.example.cloudpad.repositories.ResultWrapper
import javax.inject.Inject

data class AuthUiState(
    val email: String = "",
    val password: String = "",
    val isRegisterMode: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun isUserLoggedIn(): Boolean = authRepository.isUserLoggedIn()

    fun onEmailChange(newEmail: String) {
        _uiState.update { it.copy(email = newEmail, errorMessage = null) }
    }

    fun onPasswordChange(newPassword: String) {
        _uiState.update { it.copy(password = newPassword, errorMessage = null) }
    }

    fun toggleAuthMode() {
        _uiState.update {
            it.copy(
                isRegisterMode = !it.isRegisterMode,
                errorMessage = null
            )
        }
    }

    fun setGoogleError(message: String) {
        _uiState.update {
            it.copy(
                isLoading = false,
                errorMessage = message
            )
        }
    }

    fun submitAuth(onSuccess: () -> Unit) {
        val email = _uiState.value.email.trim()
        val password = _uiState.value.password.trim()

        if (email.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Por favor, introduza o seu email.") }
            return
        }
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            _uiState.update { it.copy(errorMessage = "Formato de email inválido.") }
            return
        }
        if (password.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Por favor, introduza a sua palavra-passe.") }
            return
        }
        if (password.length < 6) {
            _uiState.update { it.copy(errorMessage = "A palavra-passe tem de ter pelo menos 6 caracteres.") }
            return
        }

        val authFlow = if (_uiState.value.isRegisterMode) {
            authRepository.registerWithEmail(email, password)
        } else {
            authRepository.signInWithEmail(email, password)
        }

        authFlow.onEach { resultWrapper ->
            when (resultWrapper) {
                is ResultWrapper.Loading -> {
                    _uiState.update { it.copy(isLoading = true, errorMessage = null) }
                }
                is ResultWrapper.Success -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = null) }
                    onSuccess()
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

    fun loginWithGoogle(idToken: String, onSuccess: () -> Unit) {
        authRepository.signInWithGoogle(idToken).onEach { resultWrapper ->
            when (resultWrapper) {
                is ResultWrapper.Loading -> {
                    _uiState.update { it.copy(isLoading = true, errorMessage = null) }
                }
                is ResultWrapper.Success -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = null) }
                    onSuccess()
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

package upca.example.cloudpad.repositories

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

class AuthRepository @Inject constructor(
    private val auth: FirebaseAuth
) {
    fun isUserLoggedIn(): Boolean = auth.currentUser != null

    fun currentUserEmail(): String? = auth.currentUser?.email

    fun currentUserId(): String? = auth.currentUser?.uid

    fun signInWithEmail(email: String, password: String): Flow<ResultWrapper<Unit>> = flow {
        try {
            emit(ResultWrapper.Loading())
            auth.signInWithEmailAndPassword(email, password).await()
            emit(ResultWrapper.Success(Unit))
        } catch (e: Exception) {
            emit(ResultWrapper.Error(mapFirebaseErrorToPortuguese(e, isRegister = false)))
        }
    }.flowOn(Dispatchers.IO)

    fun registerWithEmail(email: String, password: String): Flow<ResultWrapper<Unit>> = flow {
        try {
            emit(ResultWrapper.Loading())
            auth.createUserWithEmailAndPassword(email, password).await()
            emit(ResultWrapper.Success(Unit))
        } catch (e: Exception) {
            emit(ResultWrapper.Error(mapFirebaseErrorToPortuguese(e, isRegister = true)))
        }
    }.flowOn(Dispatchers.IO)

    fun signInWithGoogle(idToken: String): Flow<ResultWrapper<Unit>> = flow {
        try {
            emit(ResultWrapper.Loading())
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            auth.signInWithCredential(credential).await()
            emit(ResultWrapper.Success(Unit))
        } catch (e: Exception) {
            emit(ResultWrapper.Error(mapFirebaseErrorToPortuguese(e, isRegister = false)))
        }
    }.flowOn(Dispatchers.IO)

    fun signOut() {
        auth.signOut()
    }

    private fun mapFirebaseErrorToPortuguese(exception: Exception, isRegister: Boolean): String {
        return when (exception) {
            is FirebaseAuthInvalidUserException -> "Não existe nenhuma conta associada a este email."
            is FirebaseAuthInvalidCredentialsException -> {
                if (isRegister) {
                    "O endereço de email introduzido é inválido."
                } else {
                    "Email ou palavra-passe incorretos."
                }
            }
            is FirebaseAuthUserCollisionException -> "Já existe uma conta registada com este email."
            is FirebaseAuthWeakPasswordException -> "A palavra-passe é demasiado fraca. Use pelo menos 6 caracteres com números ou símbolos."
            is FirebaseNetworkException -> "Sem ligação à rede. Verifique a sua ligação à Internet."
            is FirebaseAuthException -> {
                when (exception.errorCode) {
                    "ERROR_INVALID_EMAIL" -> "O formato do email não é válido."
                    "ERROR_WRONG_PASSWORD" -> "Palavra-passe incorreta."
                    "ERROR_USER_NOT_FOUND" -> "Utilizador não encontrado."
                    "ERROR_USER_DISABLED" -> "Esta conta foi desativada."
                    "ERROR_TOO_MANY_REQUESTS" -> "Demasiadas tentativas falhadas. Tente novamente mais tarde."
                    "ERROR_OPERATION_NOT_ALLOWED" -> "Este método de autenticação não está ativado no Firebase."
                    "ERROR_EMAIL_ALREADY_IN_USE" -> "Este email já se encontra registado."
                    else -> if (isRegister) "Erro ao criar conta. Tente novamente." else "Erro ao iniciar sessão. Tente novamente."
                }
            }
            else -> {
                val msg = exception.localizedMessage ?: ""
                when {
                    msg.contains("network error", ignoreCase = true) -> "Erro de rede. Verifique a sua ligação à Internet."
                    msg.contains("badly formatted", ignoreCase = true) -> "O formato do email não é válido."
                    msg.contains("password is invalid", ignoreCase = true) -> "Palavra-passe inválida."
                    msg.contains("no user record", ignoreCase = true) -> "Utilizador não encontrado."
                    else -> if (isRegister) "Erro ao criar conta. Tente novamente." else "Erro ao iniciar sessão. Tente novamente."
                }
            }
        }
    }
}

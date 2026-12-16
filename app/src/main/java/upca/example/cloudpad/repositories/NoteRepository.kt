package upca.example.cloudpad.repositories

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.tasks.await
import upca.example.cloudpad.models.Note
import javax.inject.Inject

class NoteRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    fun generateNoteId(): String? {
        val currentUserId = auth.currentUser?.uid ?: return null
        return db.collection("users")
            .document(currentUserId)
            .collection("notes")
            .document().id
    }

    fun fetchNotes(): Flow<ResultWrapper<List<Note>>> = flow {
        try {
            emit(ResultWrapper.Loading())
            val currentUserId = auth.currentUser?.uid
            if (currentUserId == null) {
                emit(ResultWrapper.Error("Utilizador não autenticado."))
                return@flow
            }

            db.collection("users")
                .document(currentUserId)
                .collection("notes")
                .snapshotFlow()
                .collect { snapshot ->
                    val notesList = mutableListOf<Note>()
                    for (doc in snapshot.documents) {
                        val note = doc.toObject(Note::class.java) ?: Note()
                        note.id = doc.id
                        notesList.add(note)
                    }
                    notesList.sortByDescending { it.updatedAt?.toDate() }
                    emit(ResultWrapper.Success(notesList.toList()))
                }
        } catch (e: Exception) {
            emit(ResultWrapper.Error(e.localizedMessage ?: "Erro ao carregar notas"))
        }
    }.flowOn(Dispatchers.IO)

    fun fetchNote(noteId: String): Flow<ResultWrapper<Note?>> = flow<ResultWrapper<Note?>> {
        try {
            emit(ResultWrapper.Loading())
            val currentUserId = auth.currentUser?.uid
            if (currentUserId == null) {
                emit(ResultWrapper.Error("Utilizador não autenticado."))
                return@flow
            }

            val document = db.collection("users")
                .document(currentUserId)
                .collection("notes")
                .document(noteId)
                .get()
                .await()

            if (document.exists()) {
                val note = document.toObject(Note::class.java)
                note?.id = document.id
                emit(ResultWrapper.Success(note))
            } else {
                emit(ResultWrapper.Success(null))
            }
        } catch (e: Exception) {
            emit(ResultWrapper.Error(e.localizedMessage ?: "Erro ao carregar nota"))
        }
    }.flowOn(Dispatchers.IO)

    fun saveNote(noteId: String, title: String, content: String): Flow<ResultWrapper<Unit>> = flow {
        try {
            emit(ResultWrapper.Loading())
            val currentUserId = auth.currentUser?.uid
            if (currentUserId == null) {
                emit(ResultWrapper.Error("Utilizador não autenticado."))
                return@flow
            }

            val noteData = hashMapOf(
                "id" to noteId,
                "userId" to currentUserId,
                "title" to title,
                "content" to content,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            db.collection("users")
                .document(currentUserId)
                .collection("notes")
                .document(noteId)
                .set(noteData, SetOptions.merge())
                .await()

            emit(ResultWrapper.Success(Unit))
        } catch (e: Exception) {
            emit(ResultWrapper.Error(e.localizedMessage ?: "Erro ao guardar nota"))
        }
    }.flowOn(Dispatchers.IO)

    fun deleteNote(noteId: String): Flow<ResultWrapper<Unit>> = flow {
        try {
            emit(ResultWrapper.Loading())
            val currentUserId = auth.currentUser?.uid
            if (currentUserId == null) {
                emit(ResultWrapper.Error("Utilizador não autenticado."))
                return@flow
            }

            db.collection("users")
                .document(currentUserId)
                .collection("notes")
                .document(noteId)
                .delete()
                .await()

            emit(ResultWrapper.Success(Unit))
        } catch (e: Exception) {
            emit(ResultWrapper.Error(e.localizedMessage ?: "Erro ao eliminar nota"))
        }
    }.flowOn(Dispatchers.IO)
}

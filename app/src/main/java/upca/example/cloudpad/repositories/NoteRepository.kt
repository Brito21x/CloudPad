package upca.example.cloudpad.repositories

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import upca.example.cloudpad.database.NoteDao
import upca.example.cloudpad.database.NoteEntity
import upca.example.cloudpad.database.toEntity
import upca.example.cloudpad.database.toNote
import upca.example.cloudpad.models.Note
import javax.inject.Inject

class NoteRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val noteDao: NoteDao
) {
    fun generateNoteId(): String? {
        val currentUserId = auth.currentUser?.uid ?: return null
        return db.collection("users")
            .document(currentUserId)
            .collection("notes")
            .document().id
    }

    fun observeLocalNotes(favoritesOnly: Boolean): Flow<List<Note>> {
        val currentUserId = auth.currentUser?.uid ?: return flowOf(emptyList())
        val source = if (favoritesOnly) {
            noteDao.observeFavoriteNotes(currentUserId)
        } else {
            noteDao.observeNotes(currentUserId)
        }
        return source
            .map { entities -> entities.map { it.toNote() } }
            .flowOn(Dispatchers.IO)
    }

    fun fetchNotes(): Flow<ResultWrapper<List<Note>>> = flow {
        val currentUserId = auth.currentUser?.uid
        if (currentUserId == null) {
            emit(ResultWrapper.Error("Utilizador não autenticado."))
            return@flow
        }

        try {
            emit(ResultWrapper.Loading())

            val cachedNotes = withContext(Dispatchers.IO) {
                noteDao.getNotes(currentUserId).map { it.toNote() }
            }
            if (cachedNotes.isNotEmpty()) {
                emit(ResultWrapper.Success(cachedNotes))
            }

            db.collection("users")
                .document(currentUserId)
                .collection("notes")
                .snapshotFlow()
                .collect { snapshot ->
                    val localMap = withContext(Dispatchers.IO) {
                        noteDao.getNotes(currentUserId).associateBy { it.id }
                    }
                    val notesList = mutableListOf<Note>()
                    for (doc in snapshot.documents) {
                        val note = doc.toObject(Note::class.java) ?: Note()
                        note.id = doc.id
                        if (!doc.contains("isFavorite")) {
                            note.isFavorite = localMap[doc.id]?.isFavorite ?: false
                        }
                        notesList.add(note)
                    }
                    notesList.sortByDescending { it.updatedAt?.toDate() }

                    withContext(Dispatchers.IO) {
                        noteDao.upsertNotes(notesList.map { it.toEntity() })
                    }

                    emit(ResultWrapper.Success(notesList.toList()))
                }
        } catch (e: Exception) {
            val cachedNotes = withContext(Dispatchers.IO) {
                noteDao.getNotes(currentUserId).map { it.toNote() }
            }
            if (cachedNotes.isNotEmpty()) {
                emit(ResultWrapper.Success(cachedNotes))
            } else {
                emit(ResultWrapper.Error(e.localizedMessage ?: "Erro ao carregar notas"))
            }
        }
    }.flowOn(Dispatchers.IO)

    fun fetchNote(noteId: String): Flow<ResultWrapper<Note?>> = flow<ResultWrapper<Note?>> {
        val currentUserId = auth.currentUser?.uid
        if (currentUserId == null) {
            emit(ResultWrapper.Error("Utilizador não autenticado."))
            return@flow
        }

        try {
            emit(ResultWrapper.Loading())

            val cachedNote = withContext(Dispatchers.IO) {
                noteDao.getNoteById(noteId)?.toNote()
            }
            if (cachedNote != null) {
                emit(ResultWrapper.Success(cachedNote))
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
                if (note != null) {
                    if (!document.contains("isFavorite")) {
                        note.isFavorite = cachedNote?.isFavorite ?: false
                    }
                    withContext(Dispatchers.IO) {
                        noteDao.upsertNote(note.toEntity())
                    }
                }
                emit(ResultWrapper.Success(note))
            } else if (cachedNote == null) {
                emit(ResultWrapper.Success(null))
            }
        } catch (e: Exception) {
            val cachedNote = withContext(Dispatchers.IO) {
                noteDao.getNoteById(noteId)?.toNote()
            }
            if (cachedNote != null) {
                emit(ResultWrapper.Success(cachedNote))
            } else {
                emit(ResultWrapper.Error(e.localizedMessage ?: "Erro ao carregar nota"))
            }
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

            val existing = withContext(Dispatchers.IO) {
                noteDao.getNoteById(noteId)
            }

            val localEntity = NoteEntity(
                id = noteId,
                userId = currentUserId,
                title = title,
                content = content,
                updatedAtMillis = System.currentTimeMillis(),
                isFavorite = existing?.isFavorite ?: false
            )
            withContext(Dispatchers.IO) {
                noteDao.upsertNote(localEntity)
            }

            val noteData = hashMapOf(
                "id" to noteId,
                "userId" to currentUserId,
                "title" to title,
                "content" to content,
                "isFavorite" to localEntity.isFavorite,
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

    fun toggleFavorite(noteId: String, isFavorite: Boolean): Flow<ResultWrapper<Unit>> = flow {
        try {
            emit(ResultWrapper.Loading())
            val currentUserId = auth.currentUser?.uid
            if (currentUserId == null) {
                emit(ResultWrapper.Error("Utilizador não autenticado."))
                return@flow
            }

            withContext(Dispatchers.IO) {
                noteDao.updateFavorite(noteId, isFavorite)
            }

            db.collection("users")
                .document(currentUserId)
                .collection("notes")
                .document(noteId)
                .set(mapOf("isFavorite" to isFavorite), SetOptions.merge())
                .await()

            emit(ResultWrapper.Success(Unit))
        } catch (e: Exception) {
            emit(ResultWrapper.Error(e.localizedMessage ?: "Erro ao atualizar favorito"))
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

            withContext(Dispatchers.IO) {
                noteDao.deleteNoteById(noteId)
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

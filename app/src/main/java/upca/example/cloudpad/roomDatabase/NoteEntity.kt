package upca.example.cloudpad.roomDatabase

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.google.firebase.Timestamp
import upca.example.cloudpad.models.Note
import java.util.Date

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey
    val id: String,
    val userId: String,
    val title: String,
    val content: String,
    val updatedAtMillis: Long,
    val isFavorite: Boolean = false
)

fun NoteEntity.toNote(): Note = Note(
    id = id,
    userId = userId,
    title = title,
    content = content,
    updatedAt = if (updatedAtMillis > 0L) Timestamp(Date(updatedAtMillis)) else null,
    isFavorite = isFavorite
)

fun Note.toEntity(): NoteEntity = NoteEntity(
    id = id,
    userId = userId,
    title = title,
    content = content,
    updatedAtMillis = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
    isFavorite = isFavorite
)

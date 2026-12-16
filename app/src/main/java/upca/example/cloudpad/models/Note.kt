package upca.example.cloudpad.models

import com.google.firebase.Timestamp
import com.google.firebase.firestore.PropertyName

data class Note(
    var id: String = "",
    var userId: String = "",
    var title: String = "",
    var content: String = "",
    var updatedAt: Timestamp? = null,
    @get:PropertyName("isFavorite")
    @set:PropertyName("isFavorite")
    var isFavorite: Boolean = false
)

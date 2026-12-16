package upca.example.cloudpad.roomDatabase

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [NoteEntity::class],
    version = 1,
    exportSchema = false
)
abstract class CloudPadDatabase : RoomDatabase() {

    abstract fun noteDao(): NoteDao

    companion object {
        @Volatile
        private var INSTANCE: CloudPadDatabase? = null

        fun getInstance(context: Context): CloudPadDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    CloudPadDatabase::class.java,
                    "cloudpad_database"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}

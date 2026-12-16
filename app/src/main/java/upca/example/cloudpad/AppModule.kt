package upca.example.cloudpad

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import upca.example.cloudpad.roomDatabase.CloudPadDatabase
import upca.example.cloudpad.roomDatabase.NoteDao
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun firestore(): FirebaseFirestore = FirebaseFirestore.getInstance()

    @Provides
    @Singleton
    fun auth(): FirebaseAuth = FirebaseAuth.getInstance()

    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): CloudPadDatabase =
        CloudPadDatabase.getInstance(context)

    @Provides
    @Singleton
    fun noteDao(database: CloudPadDatabase): NoteDao = database.noteDao()
}

package upca.example.cloudpad

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import dagger.hilt.android.AndroidEntryPoint
import upca.example.cloudpad.ui.screens.auth.AuthScreen
import upca.example.cloudpad.ui.screens.auth.AuthViewModel
import upca.example.cloudpad.ui.screens.noteEdit.NoteEditorScreen
import upca.example.cloudpad.ui.screens.noteList.NotesListScreen
import upca.example.cloudpad.ui.theme.CloudPadTheme

sealed class Screen(val route: String) {
    data object Auth : Screen("auth")
    data object NotesList : Screen("notes_list")
    data object NoteEditor : Screen("note_editor/{noteId}") {
        fun createRoute(noteId: String) = "note_editor/$noteId"
    }
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CloudPadTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    CloudPadNavHost()
                }
            }
        }
    }
}

@Composable
fun CloudPadNavHost(
    authViewModel: AuthViewModel = hiltViewModel()
) {
    val navController = rememberNavController()
    val startDestination = if (authViewModel.isUserLoggedIn()) {
        Screen.NotesList.route
    } else {
        Screen.Auth.route
    }

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable(route = Screen.Auth.route) {
            AuthScreen(navController = navController)
        }

        composable(route = Screen.NotesList.route) {
            NotesListScreen(navController = navController)
        }

        composable(
            route = Screen.NoteEditor.route,
            arguments = listOf(
                navArgument("noteId") {
                    type = NavType.StringType
                    defaultValue = "new"
                }
            )
        ) { backStackEntry ->
            val noteId = backStackEntry.arguments?.getString("noteId") ?: "new"
            NoteEditorScreen(
                noteId = noteId,
                navController = navController
            )
        }
    }
}

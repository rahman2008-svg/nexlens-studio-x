package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.room.Room
import com.example.model.AppDatabase
import com.example.model.Project
import com.example.repository.ProjectRepository
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.ProjectListScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.EditorViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

enum class StudioScreen {
    PROJECT_LIST,
    EDITOR
}

class MainActivity : ComponentActivity() {

    // Lazy initialization of database and repository
    private val database by lazy {
        Room.databaseBuilder(
            applicationContext,
            AppDatabase::class.java,
            "nexlens_studio_db"
        )
        .fallbackToDestructiveMigration()
        .build()
    }

    private val repository by lazy {
        ProjectRepository(applicationContext, database.projectDao())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        setContent {
            MyApplicationTheme {
                // Initialize ViewModel with Simple Custom Constructor Factory
                val editorViewModel: EditorViewModel = viewModel(
                    factory = object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T {
                            return EditorViewModel(repository) as T
                        }
                    }
                )

                val scope = rememberCoroutineScope()
                var currentScreen by remember { mutableStateOf(StudioScreen.PROJECT_LIST) }
                val projects by repository.allProjects.collectAsState(initial = emptyList())

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    AnimatedContent(
                        targetState = currentScreen,
                        label = "Studio screen transitions",
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        transitionSpec = {
                            fadeIn() togetherWith fadeOut()
                        }
                    ) { screen ->
                        when (screen) {
                            StudioScreen.PROJECT_LIST -> {
                                ProjectListScreen(
                                    projects = projects,
                                    onProjectClick = { project ->
                                        editorViewModel.loadProject(project)
                                        currentScreen = StudioScreen.EDITOR
                                    },
                                    onImportImage = { uri ->
                                        try {
                                            val inputStream = contentResolver.openInputStream(uri)
                                            if (inputStream != null) {
                                                // Generate automatic project name based on raw datetime
                                                val sessionName = "Imported Session #${projects.size + 1}"
                                                editorViewModel.startNewProjectWithUri(
                                                    context = this@MainActivity,
                                                    inputStream = inputStream,
                                                    name = sessionName
                                                )
                                                currentScreen = StudioScreen.EDITOR
                                            } else {
                                                Toast.makeText(this@MainActivity, "Failed can't read file stream", Toast.LENGTH_SHORT).show()
                                            }
                                        } catch (e: Exception) {
                                            Toast.makeText(this@MainActivity, "Import error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onCreateBlankProject = { name, w, h ->
                                        editorViewModel.startBlankProject(name, w, h)
                                        currentScreen = StudioScreen.EDITOR
                                    },
                                    onDeleteProject = { project ->
                                        scope.launch {
                                            try {
                                                repository.deleteProject(project)
                                                Toast.makeText(this@MainActivity, "Session deleted successfully", Toast.LENGTH_SHORT).show()
                                            } catch (e: Exception) {
                                                Toast.makeText(this@MainActivity, "Delete error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                )
                            }
                            StudioScreen.EDITOR -> {
                                EditorScreen(
                                    viewModel = editorViewModel,
                                    onNavigateBack = {
                                        currentScreen = StudioScreen.PROJECT_LIST
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

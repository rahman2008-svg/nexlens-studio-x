package com.example.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.example.model.Project
import com.example.model.ProjectDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.UUID

class ProjectRepository(
    private val context: Context,
    private val projectDao: ProjectDao
) {
    val allProjects: Flow<List<Project>> = projectDao.getAllProjectsFlow()

    suspend fun getProjectById(id: Int): Project? = withContext(Dispatchers.IO) {
        projectDao.getProjectById(id)
    }

    suspend fun insertProject(project: Project): Long = withContext(Dispatchers.IO) {
        projectDao.insertProject(project)
    }

    suspend fun updateProject(project: Project) = withContext(Dispatchers.IO) {
        projectDao.updateProject(project)
    }

    suspend fun deleteProject(project: Project) = withContext(Dispatchers.IO) {
        // Delete associated image file from internal storage if exits
        project.baseImageFileName?.let {
            val file = File(context.filesDir, it)
            if (file.exists()) {
                file.delete()
            }
        }
        projectDao.deleteProject(project)
    }

    suspend fun deleteProjectById(id: Int) = withContext(Dispatchers.IO) {
        projectDao.deleteProjectById(id)
    }

    // Save a Bitmap to device internal storage offline
    suspend fun saveBitmapToInternalStorage(bitmap: Bitmap, customName: String? = null): String = withContext(Dispatchers.IO) {
        val fileName = customName ?: "img_${UUID.randomUUID()}.png"
        val file = File(context.filesDir, fileName)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        fileName
    }

    // Load a Bitmap from internal storage
    suspend fun loadBitmapFromInternalStorage(fileName: String): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val file = File(context.filesDir, fileName)
            if (file.exists()) {
                BitmapFactory.decodeFile(file.absolutePath)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }

    // Copy a Bitmap from Uri stream to internal storage for editing (fully offline)
    suspend fun saveUriToInternalStorage(inputStream: InputStream): String = withContext(Dispatchers.IO) {
        val fileName = "base_img_${UUID.randomUUID()}.png"
        val file = File(context.filesDir, fileName)
        
        FileOutputStream(file).use { outputStream ->
            val buffer = ByteArray(4 * 1024)
            var read: Int
            while (inputStream.read(buffer).also { read = it } != -1) {
                outputStream.write(buffer, 0, read)
            }
            outputStream.flush()
        }
        fileName
    }
}

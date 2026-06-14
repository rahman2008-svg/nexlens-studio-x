package com.example.model

import androidx.room.*
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow

enum class ElementType { TEXT, STICKER, SHAPE }

data class CanvasElement(
    val id: String,
    val type: ElementType,
    val text: String = "",
    val colorHex: String = "#FFFFFF",
    val fontSize: Float = 24f,
    val x: Float = 150f,
    val y: Float = 150f,
    val scale: Float = 1.0f,
    val rotation: Float = 0f,
    val extraResName: String = "", // For sticker assets or shape names ("circle", "square", "star", etc.)
    val width: Float = 120f,
    val height: Float = 120f
)

@Entity(tableName = "projects")
data class Project(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val timestamp: Long = System.currentTimeMillis(),
    val baseImageFileName: String? = null, // Path/filename in App private storage
    
    // Adjustments
    val brightness: Float = 1.0f,
    val contrast: Float = 1.0f,
    val saturation: Float = 1.0f,
    
    // Filters
    val filterName: String = "Normal",
    
    // Offline AI simulation enhancements
    val sharpenAmount: Float = 0.0f,
    val noiseReductionAmount: Float = 0.0f,
    val colorEnhanceAmount: Float = 0.0f,
    val faceSmoothAmount: Float = 0.0f,
    
    // BG tools
    val bgBlurAmount: Float = 0.0f,
    val bgReplaceColorHex: String? = null, 
    
    // Canva layers (Moshi serialized JSON string)
    val serializedElements: String = "[]"
)

class ProjectConverters {
    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val listType = Types.newParameterizedType(List::class.java, CanvasElement::class.java)
    private val adapter = moshi.adapter<List<CanvasElement>>(listType)

    @TypeConverter
    fun fromElementsList(elements: List<CanvasElement>?): String {
        return adapter.toJson(elements ?: emptyList())
    }

    @TypeConverter
    fun toElementsList(data: String?): List<CanvasElement> {
        if (data.isNullOrEmpty()) return emptyList()
        return adapter.fromJson(data) ?: emptyList()
    }
}

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY timestamp DESC")
    fun getAllProjectsFlow(): Flow<List<Project>>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getProjectById(id: Int): Project?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: Project): Long

    @Update
    suspend fun updateProject(project: Project)

    @Delete
    suspend fun deleteProject(project: Project)
    
    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteProjectById(id: Int)
}

@Database(entities = [Project::class], version = 1, exportSchema = false)
@TypeConverters(ProjectConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
}

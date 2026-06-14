package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.editor.ImageProcessor
import com.example.model.CanvasElement
import com.example.model.ElementType
import com.example.model.Project
import com.example.repository.ProjectRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.util.UUID

enum class EditorTab {
    ADJUST,
    FILTERS,
    ENHANCE,
    BG_TOOLS,
    CANVA_ELEMENTS,
    TEMPLATES,
    EXPORT
}

sealed class EditorUiState {
    object Idle : EditorUiState()
    object Loading : EditorUiState()
    data class ProjectLoaded(
        val project: Project,
        val width: Int,
        val height: Int
    ) : EditorUiState()
    data class Error(val message: String) : EditorUiState()
}

class EditorViewModel(private val repository: ProjectRepository) : ViewModel() {

    // Main states
    private val _uiState = MutableStateFlow<EditorUiState>(EditorUiState.Idle)
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private val _currentTab = MutableStateFlow(EditorTab.ADJUST)
    val currentTab: StateFlow<EditorTab> = _currentTab.asStateFlow()

    private val _isProcessing = MutableStateFlow(false)
    val isProcessing: StateFlow<Boolean> = _isProcessing.asStateFlow()

    // Bitmap states
    private val _originalBitmap = MutableStateFlow<Bitmap?>(null)
    val originalBitmap: StateFlow<Bitmap?> = _originalBitmap.asStateFlow()

    private val _adjustedBitmap = MutableStateFlow<Bitmap?>(null)
    val adjustedBitmap: StateFlow<Bitmap?> = _adjustedBitmap.asStateFlow()

    // Canvas layered design elements (Canva system)
    private val _elements = MutableStateFlow<List<CanvasElement>>(emptyList())
    val elements: StateFlow<List<CanvasElement>> = _elements.asStateFlow()

    private val _selectedElementId = MutableStateFlow<String?>(null)
    val selectedElementId: StateFlow<String?> = _selectedElementId.asStateFlow()

    // Adjustment sliders (0.5 to 1.5)
    val brightness = MutableStateFlow(1.0f)
    val contrast = MutableStateFlow(1.0f)
    val saturation = MutableStateFlow(1.0f)

    // Filter state
    val selectedFilterName = MutableStateFlow("Normal")

    // AI simulations
    val sharpenAmount = MutableStateFlow(0.0f)
    val noiseReductionAmount = MutableStateFlow(0.0f)
    val colorEnhanceAmount = MutableStateFlow(0.0f)
    val faceSmoothAmount = MutableStateFlow(0.0f)

    // Background tools
    val bgBlurAmount = MutableStateFlow(0.0f)
    val bgReplaceColorHex = MutableStateFlow<String?>(null)

    // Navigation and database identity
    private var activeProject: Project? = null

    // Undo / Redo system
    private val undoStack = mutableListOf<Pair<Bitmap?, List<CanvasElement>>>()
    private val redoStack = mutableListOf<Pair<Bitmap?, List<CanvasElement>>>()

    private val _undoAvailable = MutableStateFlow(false)
    val undoAvailable: StateFlow<Boolean> = _undoAvailable.asStateFlow()

    private val _redoAvailable = MutableStateFlow(false)
    val redoAvailable: StateFlow<Boolean> = _redoAvailable.asStateFlow()

    fun selectTab(tab: EditorTab) {
        _currentTab.value = tab
    }

    // Capture state for Undo history
    private fun captureHistoryState() {
        val currentBitmap = _adjustedBitmap.value
        val currentElementsList = _elements.value.toList()
        
        undoStack.add(Pair(currentBitmap, currentElementsList))
        if (undoStack.size > 15) {
            undoStack.removeAt(0) // Limit size to prevent OutOfMemory
        }
        redoStack.clear()
        
        _undoAvailable.value = true
        _redoAvailable.value = false
    }

    fun undo() {
        if (undoStack.isNotEmpty()) {
            val currentState = Pair(_adjustedBitmap.value, _elements.value.toList())
            redoStack.add(currentState)
            _redoAvailable.value = true

            val prevState = undoStack.removeAt(undoStack.size - 1)
            _adjustedBitmap.value = prevState.first
            _elements.value = prevState.second
            _undoAvailable.value = undoStack.isNotEmpty()
        }
    }

    fun redo() {
        if (redoStack.isNotEmpty()) {
            val currentState = Pair(_adjustedBitmap.value, _elements.value.toList())
            undoStack.add(currentState)
            _undoAvailable.value = true

            val nextState = redoStack.removeAt(redoStack.size - 1)
            _adjustedBitmap.value = nextState.first
            _elements.value = nextState.second
            _redoAvailable.value = redoStack.isNotEmpty()
        }
    }

    // Start a dynamic project session from loaded local photo
    fun startNewProjectWithUri(context: Context, inputStream: InputStream, name: String) {
        viewModelScope.launch {
            _uiState.value = EditorUiState.Loading
            try {
                val fileName = repository.saveUriToInternalStorage(inputStream)
                val loadedBitmap = repository.loadBitmapFromInternalStorage(fileName)
                if (loadedBitmap != null) {
                    val initialProject = Project(
                        name = name,
                        baseImageFileName = fileName
                    )
                    val dbId = repository.insertProject(initialProject)
                    activeProject = initialProject.copy(id = dbId.toInt())
                    
                    _originalBitmap.value = loadedBitmap
                    _adjustedBitmap.value = loadedBitmap
                    _elements.value = emptyList()
                    resetSliders()
                    
                    _uiState.value = EditorUiState.ProjectLoaded(activeProject!!, loadedBitmap.width, loadedBitmap.height)
                } else {
                    _uiState.value = EditorUiState.Error("Could not decode image file")
                }
            } catch (e: Exception) {
                _uiState.value = EditorUiState.Error(e.localizedMessage ?: "Unknown initialization error")
            }
        }
    }

    // Start a pure creative blank art canvas (Canva / Preset template style)
    fun startBlankProject(name: String, width: Int, height: Int, initialBgColorHex: String = "#0F172A") {
        viewModelScope.launch {
            _uiState.value = EditorUiState.Loading
            try {
                // Generate a solid blank template background bitmap offline
                val conf = Bitmap.Config.ARGB_8888
                val bmp = Bitmap.createBitmap(width, height, conf)
                val canvas = Canvas(bmp)
                canvas.drawColor(android.graphics.Color.parseColor(initialBgColorHex))
                
                val fileName = repository.saveBitmapToInternalStorage(bmp)
                val initialProject = Project(
                    name = name,
                    baseImageFileName = fileName,
                    bgReplaceColorHex = initialBgColorHex
                )
                val dbId = repository.insertProject(initialProject)
                activeProject = initialProject.copy(id = dbId.toInt())
                
                _originalBitmap.value = bmp
                _adjustedBitmap.value = bmp
                _elements.value = emptyList()
                resetSliders()
                bgReplaceColorHex.value = initialBgColorHex
                
                _uiState.value = EditorUiState.ProjectLoaded(activeProject!!, width, height)
            } catch (e: Exception) {
                _uiState.value = EditorUiState.Error("Could not generate blank dynamic art frame: ${e.localizedMessage}")
            }
        }
    }

    // Load an existing local project
    fun loadProject(project: Project) {
        viewModelScope.launch {
            _uiState.value = EditorUiState.Loading
            try {
                activeProject = project
                val baseFileName = project.baseImageFileName
                if (baseFileName != null) {
                    val loadedBitmap = repository.loadBitmapFromInternalStorage(baseFileName)
                    if (loadedBitmap != null) {
                        _originalBitmap.value = loadedBitmap
                        _adjustedBitmap.value = loadedBitmap
                        
                        // Set up saved slider states
                        brightness.value = project.brightness
                        contrast.value = project.contrast
                        saturation.value = project.saturation
                        selectedFilterName.value = project.filterName
                        sharpenAmount.value = project.sharpenAmount
                        noiseReductionAmount.value = project.noiseReductionAmount
                        colorEnhanceAmount.value = project.colorEnhanceAmount
                        faceSmoothAmount.value = project.faceSmoothAmount
                        bgBlurAmount.value = project.bgBlurAmount
                        bgReplaceColorHex.value = project.bgReplaceColorHex
                        
                        // Deserialize canvas elements using adapter converter
                        val converter = com.example.model.ProjectConverters()
                        _elements.value = converter.toElementsList(project.serializedElements)
                        
                        // Process the saved image parameters on background thread
                        applyAllAdjustmentsAndEnhancementsOffline()
                        
                        _uiState.value = EditorUiState.ProjectLoaded(project, loadedBitmap.width, loadedBitmap.height)
                    } else {
                        _uiState.value = EditorUiState.Error("Associated image file could not be loaded")
                    }
                } else {
                    _uiState.value = EditorUiState.Error("Project file is corrupted (image missing)")
                }
            } catch (e: Exception) {
                _uiState.value = EditorUiState.Error("Load error: ${e.localizedMessage}")
            }
        }
    }

    private fun resetSliders() {
        brightness.value = 1.0f
        contrast.value = 1.0f
        saturation.value = 1.0f
        selectedFilterName.value = "Normal"
        sharpenAmount.value = 0.0f
        noiseReductionAmount.value = 0.0f
        colorEnhanceAmount.value = 0.0f
        faceSmoothAmount.value = 0.0f
        bgBlurAmount.value = 0.0f
        bgReplaceColorHex.value = null
        undoStack.clear()
        redoStack.clear()
        _undoAvailable.value = false
        _redoAvailable.value = false
    }

    // Heavy local image calculation loop scheduled on highly efficient coroutines
    fun applyAllAdjustmentsAndEnhancementsOffline() {
        val baseBmp = _originalBitmap.value ?: return
        viewModelScope.launch(Dispatchers.Default) {
            _isProcessing.value = true
            
            // 1) Apply Brightness + Contrast + Saturation + ColorMatrix LUT Filters
            var currentProcessed = ImageProcessor.applyAdjustmentsAndFilter(
                src = baseBmp,
                brightness = brightness.value,
                contrast = contrast.value,
                saturation = saturation.value,
                filterName = selectedFilterName.value
            )
            
            // 2) AI Enhancements: Edge Sharpening
            if (sharpenAmount.value > 0.01f) {
                currentProcessed = ImageProcessor.sharpenBitmap(currentProcessed, sharpenAmount.value)
            }
            
            // 3) AI Enhancements: Detail-Preserving Noise Reduction
            if (noiseReductionAmount.value > 0.01f) {
                currentProcessed = ImageProcessor.reduceNoise(currentProcessed, noiseReductionAmount.value)
            }
            
            // 4) AI Enhancements: Adaptive Color boosting
            if (colorEnhanceAmount.value > 0.01f) {
                currentProcessed = ImageProcessor.colorEnhance(currentProcessed, colorEnhanceAmount.value)
            }
            
            // 5) AI Enhancements: Face Hue Auto-smoothing selection
            if (faceSmoothAmount.value > 0.01f) {
                currentProcessed = ImageProcessor.faceSmooth(currentProcessed, faceSmoothAmount.value)
            }
            
            // 6) BG Tools: DSLR Bokeh Blur Masking
            if (bgBlurAmount.value > 0.01f) {
                currentProcessed = ImageProcessor.backgroundBlur(currentProcessed, bgBlurAmount.value)
            }
            
            // 7) BG Tools: Solid color background replace (if set)
            val solidBg = bgReplaceColorHex.value
            if (solidBg != null) {
                try {
                    val colorInt = Color.parseColor(solidBg)
                    currentProcessed = ImageProcessor.replaceBackground(currentProcessed, colorInt)
                } catch (e: Exception) {}
            }
            
            _adjustedBitmap.value = currentProcessed
            _isProcessing.value = false
        }
    }

    // Rotate current bitmap
    fun rotateImage() {
        val currentBmp = _originalBitmap.value ?: return
        captureHistoryState()
        viewModelScope.launch {
            _isProcessing.value = true
            val rotated = withContext(Dispatchers.Default) {
                ImageProcessor.rotateBitmap(currentBmp, 90f)
            }
            _originalBitmap.value = rotated
            applyAllAdjustmentsAndEnhancementsOffline()
        }
    }

    // Crop current bitmap
    fun cropImage(cropBounds: android.graphics.RectF) {
        val currentBmp = _originalBitmap.value ?: return
        captureHistoryState()
        viewModelScope.launch {
            _isProcessing.value = true
            val cropped = withContext(Dispatchers.Default) {
                ImageProcessor.cropBitmap(currentBmp, cropBounds)
            }
            _originalBitmap.value = cropped
            applyAllAdjustmentsAndEnhancementsOffline()
        }
    }

    // Resize base bitmap
    fun resizeImage(scaleFactor: Float) {
        val currentBmp = _originalBitmap.value ?: return
        captureHistoryState()
        viewModelScope.launch {
            _isProcessing.value = true
            val resized = withContext(Dispatchers.Default) {
                val newWidth = (currentBmp.width * scaleFactor).toInt().coerceAtLeast(10)
                val newHeight = (currentBmp.height * scaleFactor).toInt().coerceAtLeast(10)
                Bitmap.createScaledBitmap(currentBmp, newWidth, newHeight, true)
            }
            _originalBitmap.value = resized
            applyAllAdjustmentsAndEnhancementsOffline()
        }
    }

    // Layer System operations (Canva visual engine)
    fun addTextElement(text: String, hexColor: String = "#00FFFF") {
        captureHistoryState()
        val newEl = CanvasElement(
            id = UUID.randomUUID().toString(),
            type = ElementType.TEXT,
            text = text,
            colorHex = hexColor,
            fontSize = 32f,
            x = 200f,
            y = 250f
        )
        _elements.value = _elements.value + newEl
        _selectedElementId.value = newEl.id
    }

    fun addStickerElement(stickerName: String) {
        captureHistoryState()
        val newEl = CanvasElement(
            id = UUID.randomUUID().toString(),
            type = ElementType.STICKER,
            extraResName = stickerName,
            width = 150f,
            height = 150f,
            x = 250f,
            y = 250f
        )
        _elements.value = _elements.value + newEl
        _selectedElementId.value = newEl.id
    }

    fun addShapeElement(shapeType: String, hexColor: String = "#FF007A") {
        captureHistoryState()
        val newEl = CanvasElement(
            id = UUID.randomUUID().toString(),
            type = ElementType.SHAPE,
            extraResName = shapeType,
            colorHex = hexColor,
            width = 140f,
            height = 140f,
            x = 220f,
            y = 220f
        )
        _elements.value = _elements.value + newEl
        _selectedElementId.value = newEl.id
    }

    fun updateElementPosition(id: String, x: Float, y: Float) {
        _elements.value = _elements.value.map {
            if (it.id == id) it.copy(x = x, y = y) else it
        }
    }

    fun updateElementScaleRotation(id: String, scale: Float, rotation: Float) {
        _elements.value = _elements.value.map {
            if (it.id == id) it.copy(scale = scale, rotation = rotation) else it
        }
    }

    fun updateElementColor(id: String, colorHex: String) {
        _elements.value = _elements.value.map {
            if (it.id == id) it.copy(colorHex = colorHex) else it
        }
    }

    fun updateTextContent(id: String, newText: String) {
        _elements.value = _elements.value.map {
            if (it.id == id) it.copy(text = newText) else it
        }
    }

    fun selectElement(id: String?) {
        _selectedElementId.value = id
    }

    fun bringElementToFront(id: String) {
        captureHistoryState()
        val target = _elements.value.find { it.id == id } ?: return
        _elements.value = _elements.value.filter { it.id != id } + target
    }

    fun deleteElement(id: String) {
        captureHistoryState()
        _elements.value = _elements.value.filter { it.id != id }
        if (_selectedElementId.value == id) {
            _selectedElementId.value = null
        }
    }

    // Save active design session locally to DB
    fun saveActiveProject(customName: String? = null) {
        val proj = activeProject ?: return
        val currentBitmap = _originalBitmap.value ?: return
        val elementsList = _elements.value
        val converter = com.example.model.ProjectConverters()
        
        viewModelScope.launch {
            try {
                // First save base photo bitmap changes to disk
                repository.saveBitmapToInternalStorage(currentBitmap, proj.baseImageFileName)
                
                val updatedProject = proj.copy(
                    name = customName ?: proj.name,
                    timestamp = System.currentTimeMillis(),
                    brightness = brightness.value,
                    contrast = contrast.value,
                    saturation = saturation.value,
                    filterName = selectedFilterName.value,
                    sharpenAmount = sharpenAmount.value,
                    noiseReductionAmount = noiseReductionAmount.value,
                    colorEnhanceAmount = colorEnhanceAmount.value,
                    faceSmoothAmount = faceSmoothAmount.value,
                    bgBlurAmount = bgBlurAmount.value,
                    bgReplaceColorHex = bgReplaceColorHex.value,
                    serializedElements = converter.fromElementsList(elementsList)
                )
                
                repository.updateProject(updatedProject)
                activeProject = updatedProject
            } catch (e: Exception) {
                // Fail silently or handle
            }
        }
    }

    // Apply pre-designed template grids
    fun applyTemplate(templateName: String) {
        captureHistoryState()
        val baseBmp = _originalBitmap.value ?: return
        
        // Setup text positioning & shapes dynamically based on chosen branding layout type
        when (templateName) {
            "Social Media Banner" -> {
                _elements.value = listOf(
                    CanvasElement(
                        id = UUID.randomUUID().toString(),
                        type = ElementType.SHAPE,
                        extraResName = "square",
                        colorHex = "#000000",
                        scale = 1.0f,
                        x = 50f, y = 100f,
                        width = (baseBmp.width - 100f).coerceIn(100f, 600f),
                        height = 180f
                    ),
                    CanvasElement(
                        id = UUID.randomUUID().toString(),
                        type = ElementType.TEXT,
                        text = "EXPLORE EXTRAORDINARY",
                        colorHex = "#00F0FF",
                        fontSize = 30f,
                        x = 100f, y = 140f
                    ),
                    CanvasElement(
                        id = UUID.randomUUID().toString(),
                        type = ElementType.TEXT,
                        text = "DESIGN YOUR FUTURE WITH NEXLENS STUDIO",
                        colorHex = "#FFFFFF",
                        fontSize = 16f,
                        x = 100f, y = 210f
                    )
                )
            }
            "Neon Portrait Frame" -> {
                _elements.value = listOf(
                    CanvasElement(
                        id = UUID.randomUUID().toString(),
                        type = ElementType.SHAPE,
                        extraResName = "neon_border",
                        colorHex = "#FF007A",
                        width = 400f, height = 400f,
                        x = 50f, y = 50f
                    ),
                    CanvasElement(
                        id = UUID.randomUUID().toString(),
                        type = ElementType.TEXT,
                        text = "NEXLENS STUDIOS X",
                        colorHex = "#00F0FF",
                        fontSize = 25f,
                        x = 100f, y = 100f
                    )
                )
            }
            "Minimalist Poster" -> {
                _elements.value = listOf(
                    CanvasElement(
                        id = UUID.randomUUID().toString(),
                        type = ElementType.TEXT,
                        text = "S  I  M  P  L  I  C  I  T  Y",
                        colorHex = "#FFFFFF",
                        fontSize = 24f,
                        x = 100f, y = 150f
                    ),
                    CanvasElement(
                        id = UUID.randomUUID().toString(),
                        type = ElementType.SHAPE,
                        extraResName = "circle",
                        colorHex = "#8B5CF6",
                        width = 80f, height = 80f,
                        x = 200f, y = 300f
                    )
                )
            }
        }
    }

    // Core high quality composition exporter (composites elements directly onto bitmap offline)
    suspend fun generateExportedBitmap(qualityFactor: Float = 1.0f): Bitmap = withContext(Dispatchers.Default) {
        val bgBmp = _adjustedBitmap.value ?: Bitmap.createBitmap(800, 800, Bitmap.Config.ARGB_8888)
        
        // Scale composite frame if requested
        val exportWidth = (bgBmp.width * qualityFactor).toInt()
        val exportHeight = (bgBmp.height * qualityFactor).toInt()
        
        val compositeBmp = Bitmap.createBitmap(exportWidth, exportHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(compositeBmp)
        
        // Draw primary base photo
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val srcRect = Rect(0, 0, bgBmp.width, bgBmp.height)
        val destRect = Rect(0, 0, exportWidth, exportHeight)
        canvas.drawBitmap(bgBmp, srcRect, destRect, paint)
        
        // Apply overlays scaling correspondingly
        val scaleRatioX = exportWidth.toFloat() / bgBmp.width.toFloat()
        val scaleRatioY = exportHeight.toFloat() / bgBmp.height.toFloat()
        
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        
        val elementPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        for (el in _elements.value) {
            canvas.save()
            
            // Re-apply coordinates based on export scale factor
            val ex = el.x * scaleRatioX
            val ey = el.y * scaleRatioY
            
            canvas.translate(ex, ey)
            canvas.rotate(el.rotation)
            canvas.scale(el.scale * scaleRatioX, el.scale * scaleRatioY)
            
            try {
                when (el.type) {
                    ElementType.TEXT -> {
                        textPaint.color = Color.parseColor(el.colorHex)
                        textPaint.textSize = el.fontSize
                        
                        // Handle simple text height alignment offset
                        canvas.drawText(el.text, 0f, el.fontSize, textPaint)
                    }
                    ElementType.SHAPE -> {
                        elementPaint.color = Color.parseColor(el.colorHex)
                        val w = el.width
                        val h = el.height
                        
                        when (el.extraResName) {
                            "circle" -> {
                                canvas.drawCircle(w/2f, h/2f, w/2f, elementPaint)
                            }
                            "square" -> {
                                canvas.drawRect(0f, 0f, w, h, elementPaint)
                            }
                            "neon_border" -> {
                                elementPaint.style = Paint.Style.STROKE
                                elementPaint.strokeWidth = 8f
                                canvas.drawRect(0f, 0f, w, h, elementPaint)
                                elementPaint.style = Paint.Style.FILL // reset
                            }
                            else -> {
                                // Default square
                                canvas.drawRect(0f, 0f, w, h, elementPaint)
                            }
                        }
                    }
                    ElementType.STICKER -> {
                        // Draw simulated styled visual shapes for stickers offline without physical assets
                        val color = when (el.extraResName) {
                            "neon_star" -> Color.CYAN
                            "love_badge" -> Color.RED
                            "gradient_accent" -> Color.MAGENTA
                            else -> Color.YELLOW
                        }
                        elementPaint.color = color
                        
                        if (el.extraResName == "love_badge") {
                            canvas.drawCircle(el.width/2f, el.width/2f, el.width/2f, elementPaint)
                        } else {
                            canvas.drawRect(0f, 0f, el.width, el.height, elementPaint)
                        }
                    }
                }
            } catch (e: Exception) {}
            
            canvas.restore()
        }
        
        compositeBmp
    }
}

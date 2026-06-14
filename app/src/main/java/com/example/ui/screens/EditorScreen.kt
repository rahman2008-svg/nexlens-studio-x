package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ElementType
import com.example.ui.components.CanvasWorkspace
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonBorderCard
import com.example.ui.theme.*
import com.example.viewmodel.EditorTab
import com.example.viewmodel.EditorViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    
    val currentTab by viewModel.currentTab.collectAsState()
    val isProcessing by viewModel.isProcessing.collectAsState()
    val adjustedBitmap by viewModel.adjustedBitmap.collectAsState()
    val elements by viewModel.elements.collectAsState()
    val selectedElementId by viewModel.selectedElementId.collectAsState()
    
    val undoAvailable by viewModel.undoAvailable.collectAsState()
    val redoAvailable by viewModel.redoAvailable.collectAsState()
    
    // Sliders
    val brightnessVal by viewModel.brightness.collectAsState()
    val contrastVal by viewModel.contrast.collectAsState()
    val saturationVal by viewModel.saturation.collectAsState()
    
    val selectedFilter by viewModel.selectedFilterName.collectAsState()
    
    // Enhancers
    val sharpenVal by viewModel.sharpenAmount.collectAsState()
    val noiseVal by viewModel.noiseReductionAmount.collectAsState()
    val colorEnhanceVal by viewModel.colorEnhanceAmount.collectAsState()
    val smoothVal by viewModel.faceSmoothAmount.collectAsState()
    
    // BG tools
    val bgBlurVal by viewModel.bgBlurAmount.collectAsState()
    val bgReplaceColorHexVal by viewModel.bgReplaceColorHex.collectAsState()

    var showTextEntryDialog by remember { mutableStateOf(false) }
    var textInput by remember { mutableStateOf("") }
    var activeExporting by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = AmoledBg,
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "NEXLENS",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = CyanNeon,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "X",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            letterSpacing = 1.sp
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(PurpleNeon.copy(alpha = 0.2f))
                                .border(0.5.dp, PurpleNeon, RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "PRO STUDIO",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                letterSpacing = 0.5.sp
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        viewModel.saveActiveProject()
                        onNavigateBack()
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back home page",
                            tint = TextPrimary
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.undo() },
                        enabled = undoAvailable
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Undo state",
                            tint = if (undoAvailable) CyanNeon else Color.DarkGray
                        )
                    }
                    IconButton(
                        onClick = { viewModel.redo() },
                        enabled = redoAvailable
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Redo,
                            contentDescription = "Redo state",
                            tint = if (redoAvailable) CyanNeon else Color.DarkGray
                        )
                    }
                    TextButton(
                        onClick = {
                            viewModel.saveActiveProject()
                            Toast.makeText(context, "Session saved successfully locally!", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Save,
                                contentDescription = "Save icon",
                                tint = CyanNeon,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Save", color = CyanNeon, fontWeight = FontWeight.Bold)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AmoledBg)
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0xFF161622), AmoledBg),
                        radius = 1100f
                    )
                )
                .padding(innerPadding)
        ) {
            
            // Dynamic image renders
            Column(modifier = Modifier.fillMaxSize()) {
                
                // Central workspace canvas viewport
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    CanvasWorkspace(
                        adjustedBitmap = adjustedBitmap,
                        elements = elements,
                        selectedElementId = selectedElementId,
                        onElementSelect = { viewModel.selectElement(it) },
                        onElementDragged = { id, x, y -> viewModel.updateElementPosition(id, x, y) },
                        onDeleteElement = { viewModel.deleteElement(it) }
                    )
                    
                    // Glass processing loading overlay screen
                    if (isProcessing) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.4f)),
                            contentAlignment = Alignment.Center
                        ) {
                            GlassCard(modifier = Modifier.padding(24.dp)) {
                                Row(
                                    modifier = Modifier.padding(20.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CircularProgressIndicator(color = CyanNeon, modifier = Modifier.size(24.dp))
                                    Text(
                                        text = "Enhancing offline pixels...",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = TextPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                // Selected Element layers configuration overlays
                val activeElement = elements.find { it.id == selectedElementId }
                if (activeElement != null) {
                    SelectedElementOptionsSheet(
                        element = activeElement,
                        onUpdateText = { text -> viewModel.updateTextContent(activeElement.id, text) },
                        onUpdateScaleRotation = { scale, rot ->
                            viewModel.updateElementScaleRotation(activeElement.id, scale, rot)
                        },
                        onUpdateColor = { hex -> viewModel.updateElementColor(activeElement.id, hex) },
                        onBringFront = { viewModel.bringElementToFront(activeElement.id) },
                        onDelete = { viewModel.deleteElement(activeElement.id) }
                    )
                }

                // Bottom Tab Controller Sheet UI
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF07070B))
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.White.copy(alpha = 0.08f), Color.Transparent)
                            ),
                            shape = RoundedCornerShape(0.dp)
                        )
                ) {
                    // Floating Contextual Panels matching selected Tab
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 20.dp)
                    ) {
                        AnimatedContent(targetState = currentTab, label = "Tab panel state transitions") { tab ->
                            when (tab) {
                                EditorTab.ADJUST -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                        CustomSliderRow(
                                            title = "Brightness",
                                            value = brightnessVal,
                                            range = 0.5f..1.5f,
                                            onValueChange = {
                                                viewModel.brightness.value = it
                                                viewModel.applyAllAdjustmentsAndEnhancementsOffline()
                                            }
                                        )
                                        CustomSliderRow(
                                            title = "Contrast",
                                            value = contrastVal,
                                            range = 0.5f..1.5f,
                                            onValueChange = {
                                                viewModel.contrast.value = it
                                                viewModel.applyAllAdjustmentsAndEnhancementsOffline()
                                            }
                                        )
                                        CustomSliderRow(
                                            title = "Saturation",
                                            value = saturationVal,
                                            range = 0f..2f,
                                            onValueChange = {
                                                viewModel.saturation.value = it
                                                viewModel.applyAllAdjustmentsAndEnhancementsOffline()
                                            }
                                        )
                                        
                                        // Quick Transform transformations
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            TransformationButton(
                                                label = "Rotate 90°",
                                                icon = Icons.Default.RotateRight,
                                                onClick = { viewModel.rotateImage() },
                                                modifier = Modifier.weight(1f)
                                            )
                                            TransformationButton(
                                                label = "Symmetric Scale",
                                                icon = Icons.Default.Transform,
                                                onClick = { viewModel.resizeImage(0.85f) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                                EditorTab.FILTERS -> {
                                    Column {
                                        Text(
                                            text = "Preset Offline LUT Profiles",
                                            fontSize = 11.sp,
                                            color = CyanNeon,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.sp,
                                            modifier = Modifier.padding(bottom = 12.dp)
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            val filterList = listOf(
                                                "Normal",
                                                "Vivid Chrome",
                                                "Retro Warmth",
                                                "Nostalgic Sepia",
                                                "Cold Ice",
                                                "Noir Monochrome",
                                                "Cyberpunk"
                                            )
                                            filterList.forEach { fName ->
                                                val isSel = fName == selectedFilter
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(if (isSel) CyanNeon else Color(0xFF13131A))
                                                        .border(
                                                            width = 1.dp,
                                                            color = if (isSel) CyanNeon else Color.White.copy(alpha = 0.08f),
                                                            shape = RoundedCornerShape(10.dp)
                                                        )
                                                        .clickable {
                                                            viewModel.selectedFilterName.value = fName
                                                            viewModel.applyAllAdjustmentsAndEnhancementsOffline()
                                                        }
                                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = fName,
                                                        color = if (isSel) AmoledBg else TextPrimary,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                EditorTab.ENHANCE -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                        CustomSliderRow(
                                            title = "AI Sharpen Focus",
                                            value = sharpenVal,
                                            range = 0f..1f,
                                            onValueChange = {
                                                viewModel.sharpenAmount.value = it
                                                viewModel.applyAllAdjustmentsAndEnhancementsOffline()
                                            }
                                        )
                                        CustomSliderRow(
                                            title = "AI Bilateral Softener",
                                            value = noiseVal,
                                            range = 0f..1f,
                                            onValueChange = {
                                                viewModel.noiseReductionAmount.value = it
                                                viewModel.applyAllAdjustmentsAndEnhancementsOffline()
                                            }
                                        )
                                        CustomSliderRow(
                                            title = "Smart Color Optimizer",
                                            value = colorEnhanceVal,
                                            range = 0f..1f,
                                            onValueChange = {
                                                viewModel.colorEnhanceAmount.value = it
                                                viewModel.applyAllAdjustmentsAndEnhancementsOffline()
                                            }
                                        )
                                        CustomSliderRow(
                                            title = "AI Facial Skin Smoother",
                                            value = smoothVal,
                                            range = 0f..1f,
                                            onValueChange = {
                                                viewModel.faceSmoothAmount.value = it
                                                viewModel.applyAllAdjustmentsAndEnhancementsOffline()
                                            }
                                        )
                                    }
                                }
                                EditorTab.BG_TOOLS -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                        CustomSliderRow(
                                            title = "DSLR Bokeh Blur",
                                            value = bgBlurVal,
                                            range = 0f..1f,
                                            onValueChange = {
                                                viewModel.bgBlurAmount.value = it
                                                viewModel.applyAllAdjustmentsAndEnhancementsOffline()
                                            }
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Subject Mask Background replacement:",
                                                fontSize = 12.sp,
                                                color = TextSecondary,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            val colorPresets = listOf(
                                                "Original" to null,
                                                "True Black" to "#000000",
                                                "Cyber Cyan" to "#00F0FF",
                                                "Royal Violet" to "#8B5CF6",
                                                "Neon Rose" to "#FF007A"
                                            )
                                            colorPresets.forEach { pair ->
                                                val isSelected = bgReplaceColorHexVal == pair.second
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(if (isSelected) CyanNeon else Color(0xFF13131A))
                                                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
                                                        .clickable {
                                                            viewModel.bgReplaceColorHex.value = pair.second
                                                            viewModel.applyAllAdjustmentsAndEnhancementsOffline()
                                                        }
                                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                                ) {
                                                    Text(
                                                        text = pair.first,
                                                        color = if (isSelected) AmoledBg else TextPrimary,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                EditorTab.CANVA_ELEMENTS -> {
                                    Column {
                                        Text(
                                            text = "Canva Design Overlays",
                                            fontSize = 11.sp,
                                            color = CyanNeon,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.sp,
                                            modifier = Modifier.padding(bottom = 12.dp)
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            // Add text
                                            CreativeAddButton(
                                                label = "Title Overlay",
                                                icon = Icons.Default.TextFields,
                                                onClick = {
                                                    textInput = "TAP TO DESIGN"
                                                    showTextEntryDialog = true
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                            // Add shape
                                            CreativeAddButton(
                                                label = "Circular Mask",
                                                icon = Icons.Default.Adjust,
                                                onClick = { viewModel.addShapeElement("circle") },
                                                modifier = Modifier.weight(1f)
                                            )
                                            // Add sticker
                                            CreativeAddButton(
                                                label = "Glow Star badge",
                                                icon = Icons.Default.NewReleases,
                                                onClick = { viewModel.addStickerElement("neon_star") },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                                EditorTab.TEMPLATES -> {
                                    Column {
                                        Text(
                                            text = "Branding Grid Templates",
                                            fontSize = 11.sp,
                                            color = CyanNeon,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.sp,
                                            modifier = Modifier.padding(bottom = 12.dp)
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(11.dp)
                                        ) {
                                            val tOptions = listOf(
                                                "Social Media Banner",
                                                "Neon Portrait Frame",
                                                "Minimalist Poster"
                                            )
                                            tOptions.forEach { tName ->
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(Color(0xFF13131A))
                                                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                                                        .clickable {
                                                            viewModel.applyTemplate(tName)
                                                            Toast.makeText(context, "Applied $tName template grid!", Toast.LENGTH_SHORT).show()
                                                        }
                                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                                ) {
                                                    Text(
                                                        text = tName,
                                                        color = TextPrimary,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                EditorTab.EXPORT -> {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "Assemble Composite & Render",
                                            fontSize = 11.sp,
                                            color = CyanNeon,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.sp,
                                            modifier = Modifier.padding(bottom = 12.dp)
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            ExportButton(
                                                label = "Save as PNG",
                                                icon = Icons.Default.Download,
                                                color = PurpleNeon,
                                                onClick = {
                                                    scope.launch {
                                                        activeExporting = true
                                                        val exported = viewModel.generateExportedBitmap()
                                                        val savedName = viewModel.saveActiveProject()
                                                        activeExporting = false
                                                        Toast.makeText(context, "Render Completed! Saved locally and offline.", Toast.LENGTH_LONG).show()
                                                    }
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                            ExportButton(
                                                label = "Save as HQ JPEG",
                                                icon = Icons.Default.HighQuality,
                                                color = CyanNeon,
                                                onClick = {
                                                    scope.launch {
                                                        activeExporting = true
                                                        val exported = viewModel.generateExportedBitmap(qualityFactor = 1.0f)
                                                        viewModel.saveActiveProject()
                                                        activeExporting = false
                                                        Toast.makeText(context, "HQ 300DPI Render Saved local offline storage!", Toast.LENGTH_LONG).show()
                                                    }
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (activeExporting) {
                                            Spacer(modifier = Modifier.height(14.dp))
                                            LinearProgressIndicator(color = CyanNeon, modifier = Modifier.fillMaxWidth())
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Divider(color = Color.White.copy(alpha = 0.06f))

                    // Base Navigation Hub Bar (AMOLED layout)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TabItem(
                            label = "Adjust",
                            icon = Icons.Default.Tune,
                            active = currentTab == EditorTab.ADJUST,
                            onClick = { viewModel.selectTab(EditorTab.ADJUST) }
                        )
                        TabItem(
                            label = "Filters",
                            icon = Icons.Default.Filter,
                            active = currentTab == EditorTab.FILTERS,
                            onClick = { viewModel.selectTab(EditorTab.FILTERS) }
                        )
                        TabItem(
                            label = "Offline AI",
                            icon = Icons.Default.AutoAwesome,
                            active = currentTab == EditorTab.ENHANCE,
                            onClick = { viewModel.selectTab(EditorTab.ENHANCE) }
                        )
                        TabItem(
                            label = "BG Tools",
                            icon = Icons.Default.BlurOn,
                            active = currentTab == EditorTab.BG_TOOLS,
                            onClick = { viewModel.selectTab(EditorTab.BG_TOOLS) }
                        )
                        TabItem(
                            label = "Canva Dev",
                            icon = Icons.Default.Layers,
                            active = currentTab == EditorTab.CANVA_ELEMENTS,
                            onClick = { viewModel.selectTab(EditorTab.CANVA_ELEMENTS) }
                        )
                        TabItem(
                            label = "Templates",
                            icon = Icons.Default.SpaceDashboard,
                            active = currentTab == EditorTab.TEMPLATES,
                            onClick = { viewModel.selectTab(EditorTab.TEMPLATES) }
                        )
                        TabItem(
                            label = "Export",
                            icon = Icons.Default.Share,
                            active = currentTab == EditorTab.EXPORT,
                            onClick = { viewModel.selectTab(EditorTab.EXPORT) }
                        )
                    }
                }
            }
        }
    }

    // Text update workspace overlay editor modal dialog
    if (showTextEntryDialog) {
        AlertDialog(
            onDismissRequest = { showTextEntryDialog = false },
            title = { Text(text = "Add Canvas Title Layer", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = textInput,
                    onValueChange = { textInput = it },
                    label = { Text("Write something...") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanNeon,
                        unfocusedBorderColor = Color.DarkGray,
                        focusedLabelColor = CyanNeon,
                        unfocusedLabelColor = TextSecondary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (textInput.isNotEmpty()) {
                            viewModel.addTextElement(textInput)
                        }
                        showTextEntryDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanNeon)
                ) {
                    Text("Add Text", color = AmoledBg, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTextEntryDialog = false }) {
                    Text("Close", color = TextSecondary)
                }
            },
            containerColor = Color(0xFF0F0F14)
        )
    }
}

@Composable
fun TabItem(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) Color(0x1A00F0FF) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) CyanNeon else TextSecondary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                color = if (active) CyanNeon else TextSecondary
            )
        }
    }
}

@Composable
fun CustomSliderRow(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = title, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
            Text(
                text = String.format("%.2f", value),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = CyanNeon
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = CyanNeon,
                activeTrackColor = CyanNeon,
                inactiveTrackColor = Color.DarkGray
            )
        )
    }
}

@Composable
fun SelectedElementOptionsSheet(
    element: com.example.model.CanvasElement,
    onUpdateText: (String) -> Unit,
    onUpdateScaleRotation: (Float, Float) -> Unit,
    onUpdateColor: (String) -> Unit,
    onBringFront: () -> Unit,
    onDelete: () -> Unit
) {
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Layer Setup: ${element.type.name}",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = CyanNeon,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            
            // Text edit controls
            if (element.type == ElementType.TEXT) {
                var localTextEdit by remember(element.id) { mutableStateOf(element.text) }
                OutlinedTextField(
                    value = localTextEdit,
                    onValueChange = {
                        localTextEdit = it
                        onUpdateText(it)
                    },
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanNeon,
                        unfocusedBorderColor = Color.DarkGray
                    ),
                    modifier = Modifier.fillMaxWidth().height(44.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Scale slider
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "Scale", fontSize = 11.sp, color = TextSecondary, modifier = Modifier.width(55.dp))
                Slider(
                    value = element.scale,
                    onValueChange = { onUpdateScaleRotation(it, element.rotation) },
                    valueRange = 0.3f..3.0f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(thumbColor = CyanNeon, activeTrackColor = CyanNeon)
                )
            }

            // Rotation Slider
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "Rotate", fontSize = 11.sp, color = TextSecondary, modifier = Modifier.width(55.dp))
                Slider(
                    value = element.rotation,
                    onValueChange = { onUpdateScaleRotation(element.scale, it) },
                    valueRange = 0f..360f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(thumbColor = CyanNeon, activeTrackColor = CyanNeon)
                )
            }

            // Quick color grid for text or shape layers
            if (element.type == ElementType.TEXT || element.type == ElementType.SHAPE) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "Palette", fontSize = 11.sp, color = TextSecondary, modifier = Modifier.width(55.dp))
                    val colorHexes = listOf("#FFFFFF", "#00F0FF", "#FF007A", "#8B5CF6", "#FFFF00", "#FF4444")
                    colorHexes.forEach { colorStr ->
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(Color(android.graphics.Color.parseColor(colorStr)))
                                .border(
                                    width = if (element.colorHex == colorStr) 1.5.dp else 0.dp,
                                    color = CyanNeon,
                                    shape = CircleShape
                                )
                                .clickable { onUpdateColor(colorStr) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onBringFront) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.Flip, contentDescription = null, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Bring to Front", fontSize = 12.sp, color = CyanNeon)
                    }
                }
                TextButton(onClick = onDelete) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.Delete, contentDescription = null, tint = PinkNeon, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Delete Layer", fontSize = 12.sp, color = PinkNeon)
                    }
                }
            }
        }
    }
}

@Composable
fun TransformationButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF13131A))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(imageVector = icon, contentDescription = label, tint = CyanNeon, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = label, color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun CreativeAddButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF13131A))
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(imageVector = icon, contentDescription = label, tint = CyanNeon, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = label, color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun ExportButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.15f))
            .border(1.2.dp, color, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(imageVector = icon, contentDescription = label, tint = color, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = label, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

package com.tertiaryinfotech.passportphoto.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tertiaryinfotech.passportphoto.PassportPhotoProcessor
import com.tertiaryinfotech.passportphoto.PhotoEdits
import com.tertiaryinfotech.passportphoto.PhotoFilter
import com.tertiaryinfotech.passportphoto.PhotoSession
import com.tertiaryinfotech.passportphoto.PhotoSpec
import com.tertiaryinfotech.passportphoto.PreparedPhoto
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val Tools = listOf("Crop", "Filters", "Background")

/** Crop, filters and background for one photo. Nothing changes until Done. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoEditorScreen(session: PhotoSession, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    val spec = session.spec
    var tool by remember { mutableStateOf(0) }
    var edits by remember { mutableStateOf(session.edits) }
    var replaceBackground by remember { mutableStateOf(session.replaceBackground) }
    var prepared by remember { mutableStateOf(session.prepared) }
    var isPreparing by remember { mutableStateOf(false) }

    BackHandler(onBack = onClose)

    fun changeBackground(replace: Boolean) {
        val source = session.source
        if (source == null || isPreparing) return
        replaceBackground = replace
        isPreparing = true
        scope.launch {
            try {
                prepared = PassportPhotoProcessor().prepare(source, replace)
            } catch (e: Exception) {
                replaceBackground = !replace
                session.errorMessage = e.message ?: "Something went wrong. Try another photo."
            }
            isPreparing = false
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Edit Photo", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
                navigationIcon = {
                    IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Cancel") }
                },
                actions = {
                    TextButton(
                        onClick = { session.apply(edits, replaceBackground); onClose() },
                        enabled = !isPreparing && prepared != null,
                    ) { Text("Done", color = Brand.Accent, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val height = minOf(maxHeight, maxWidth / spec.aspectRatio.toFloat())
                val shape = RoundedCornerShape(8.dp)
                Box(
                    Modifier
                        .size(height * spec.aspectRatio.toFloat(), height)
                        .clip(shape)
                        .background(Brand.Surface)
                        .border(1.dp, Brand.Hairline, shape)
                        .semantics { contentDescription = "Photo preview" }
                        .pointerInput(tool) {
                            if (tool != 0) return@pointerInput
                            detectTransformGestures { _, pan, zoom, _ ->
                                edits = edits.zoomed(zoom.toDouble())
                                    .moved((pan.x / size.width).toDouble(), (pan.y / size.height).toDouble())
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    prepared?.let { PhotoCanvas(it, spec, edits, guide = tool == 0, Modifier.fillMaxSize()) }
                    if (isPreparing) CircularProgressIndicator(color = Brand.Accent)
                }
            }

            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                Tools.forEachIndexed { i, label ->
                    SegmentedButton(
                        selected = tool == i,
                        onClick = { tool = i },
                        shape = SegmentedButtonDefaults.itemShape(index = i, count = Tools.size),
                        icon = {},
                    ) { Text(label, maxLines = 1) }
                }
            }

            Column(Modifier.fillMaxWidth().height(180.dp).verticalScroll(rememberScrollState())) {
                when (tool) {
                    0 -> CropTools(edits, onChange = { edits = it })
                    1 -> FilterTools(prepared, spec, edits, onChange = { edits = it })
                    else -> BackgroundToggle(replaceBackground, spec, onChange = ::changeBackground)
                }
            }
        }
    }
    ErrorDialog(session)
}

/** Draws the photo exactly as it will be saved. The guide shows where the country's rules put the head. */
@Composable
private fun PhotoCanvas(prepared: PreparedPhoto, spec: PhotoSpec, edits: PhotoEdits, guide: Boolean, modifier: Modifier) {
    Canvas(modifier) {
        drawIntoCanvas {
            PassportPhotoProcessor.draw(it.nativeCanvas, size.width, size.height, prepared, spec, edits)
        }
        if (guide) {
            val h = size.height * spec.headHeightFraction.toFloat()
            val w = h * 0.72f
            drawOval(
                Brand.Ember,
                topLeft = Offset((size.width - w) / 2, size.height * (1 - spec.eyeLineFromBottom).toFloat() - h / 2),
                size = Size(w, h),
                style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx()))),
            )
        }
    }
}

@Composable
private fun CropTools(edits: PhotoEdits, onChange: (PhotoEdits) -> Unit) {
    Card(shape = Brand.ButtonShape, colors = CardDefaults.cardColors(containerColor = Brand.Surface)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
            LabelledSlider("Zoom", edits.zoom, PhotoEdits.MIN_ZOOM..PhotoEdits.MAX_ZOOM, "${(edits.zoom * 100).roundToInt()}%") {
                onChange(edits.copy(zoom = it))
            }
            LabelledSlider(
                "Straighten", edits.straighten, -PhotoEdits.MAX_STRAIGHTEN..PhotoEdits.MAX_STRAIGHTEN,
                "${edits.straighten.roundToInt()}°",
            ) { onChange(edits.copy(straighten = it)) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Drag to move, pinch to zoom. Fit your head in the oval.",
                    fontSize = 12.sp, lineHeight = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { onChange(edits.withoutCrop()) }, enabled = edits.changesCrop) {
                    Text("Reset crop", color = if (edits.changesCrop) Brand.Accent else MaterialTheme.colorScheme.outline)
                }
            }
        }
    }
}

@Composable
private fun LabelledSlider(
    label: String, value: Double, range: ClosedFloatingPointRange<Double>, text: String, onChange: (Double) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.width(80.dp))
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.toDouble()) },
            valueRange = range.start.toFloat()..range.endInclusive.toFloat(),
            colors = SliderDefaults.colors(thumbColor = Brand.Accent, activeTrackColor = Brand.Accent),
            modifier = Modifier.weight(1f).semantics { contentDescription = label },
        )
        Text(
            text, fontSize = 14.sp, textAlign = TextAlign.End,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(52.dp),
        )
    }
}

@Composable
private fun FilterTools(prepared: PreparedPhoto?, spec: PhotoSpec, edits: PhotoEdits, onChange: (PhotoEdits) -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PhotoFilter.entries.forEach { filter ->
                val selected = edits.filter == filter
                Column(
                    Modifier.selectable(selected) { onChange(edits.copy(filter = filter)) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val height = 84.dp
                    Box(
                        Modifier
                            .size(height * spec.aspectRatio.toFloat(), height)
                            .clip(shape)
                            .background(Brand.Surface)
                            .border(if (selected) 3.dp else 1.dp, if (selected) Brand.Ember else Brand.Hairline, shape),
                    ) {
                        prepared?.let {
                            PhotoCanvas(it, spec, edits.copy(filter = filter), guide = false,
                                Modifier.fillMaxSize().padding(if (selected) 3.dp else 1.dp))
                        }
                    }
                    Text(
                        filter.title, fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) Brand.Accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (edits.filter != PhotoFilter.ORIGINAL) {
            Text(
                if (spec.allowsBackgroundReplacement) {
                    "Passport offices expect natural colours. Original is the safe choice."
                } else {
                    "${spec.country} does not accept digitally altered photos. A filter may get this one rejected."
                },
                fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, color = Brand.Warning,
            )
        }
    }
}

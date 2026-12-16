package com.framed.camera.ui.editor

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.framed.camera.editor.BorderStyle
import com.framed.camera.editor.ExifSpecsFormatter
import com.framed.camera.editor.FilmLabViewModel
import com.framed.camera.editor.FilmPreset
import com.framed.camera.ui.theme.DarkBackground
import com.framed.camera.ui.theme.FilmAmber
import java.util.Locale

@Composable
fun FilmLabScreen(
    viewModel: FilmLabViewModel,
    onBackToCamera: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val adj = state.adjustments

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .statusBarsPadding()
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBackToCamera) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to Camera",
                    tint = Color.White
                )
            }
            Text(
                text = "Film Lab",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White
            )
            Button(
                onClick = viewModel::exportFullResolution,
                enabled = !state.isExporting
            ) {
                Icon(Icons.Default.Download, contentDescription = null)
                Text(
                    text = if (state.isExporting) " Saving..." else " Save",
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
        }

        // Preview Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            val bmp = state.previewBitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Film Lab Preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (state.isProcessing || state.isExporting) {
                CircularProgressIndicator(color = FilmAmber)
            }
        }

        state.exportMessage?.let { msg ->
            Surface(
                color = FilmAmber.copy(alpha = 0.2f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .fillMaxWidth()
            ) {
                Text(
                    text = msg,
                    color = FilmAmber,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        // Controls Panel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.95f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = ExifSpecsFormatter.formatSpecsLine(state.exif),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.65f)
            )

            Text("Film Stock", style = MaterialTheme.typography.labelLarge, color = Color.White)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(FilmPreset.entries) { preset ->
                    FilterChip(
                        selected = adj.preset == preset,
                        onClick = { viewModel.updateAdjustments { it.copy(preset = preset) } },
                        label = { Text(preset.displayName) }
                    )
                }
            }

            Text("Frame Border", style = MaterialTheme.typography.labelLarge, color = Color.White)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(BorderStyle.entries) { border ->
                    FilterChip(
                        selected = adj.borderStyle == border,
                        onClick = { viewModel.updateAdjustments { it.copy(borderStyle = border) } },
                        label = { Text(border.label) }
                    )
                }
            }

            if (adj.borderStyle == BorderStyle.SPECS || adj.borderStyle == BorderStyle.NEGATIVE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Date Stamp", color = Color.White, style = MaterialTheme.typography.labelMedium)
                    Switch(
                        checked = adj.showDateStamp,
                        onCheckedChange = { show ->
                            viewModel.updateAdjustments { it.copy(showDateStamp = show) }
                        }
                    )
                }
            }
            if (adj.borderStyle == BorderStyle.SPECS) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("EXIF Text", color = Color.White, style = MaterialTheme.typography.labelMedium)
                    Switch(
                        checked = adj.showExifText,
                        onCheckedChange = { show ->
                            viewModel.updateAdjustments { it.copy(showExifText = show) }
                        }
                    )
                }
            }

            LabSlider(
                label = "Exposure (${String.format(Locale.US, "%+.2f", adj.exposureEv)} EV)",
                value = adj.exposureEv,
                range = -2f..2f,
                onChange = { v -> viewModel.updateAdjustments { it.copy(exposureEv = v) } }
            )
            LabSlider(
                label = "Contrast (${String.format(Locale.US, "%.2f", adj.contrast)})",
                value = adj.contrast,
                range = 0.6f..1.5f,
                onChange = { v -> viewModel.updateAdjustments { it.copy(contrast = v) } }
            )
            LabSlider(
                label = "Film Grain (${(adj.grain * 100).toInt()}%)",
                value = adj.grain,
                range = 0f..1f,
                onChange = { v -> viewModel.updateAdjustments { it.copy(grain = v) } }
            )
            LabSlider(
                label = "Halation (${(adj.halation * 100).toInt()}%)",
                value = adj.halation,
                range = 0f..1f,
                onChange = { v -> viewModel.updateAdjustments { it.copy(halation = v) } }
            )
            LabSlider(
                label = "Vignette (${(adj.vignette * 100).toInt()}%)",
                value = adj.vignette,
                range = 0f..1f,
                onChange = { v -> viewModel.updateAdjustments { it.copy(vignette = v) } }
            )
        }
    }
}

@Composable
private fun LabSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.85f)
        )
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range
        )
    }
}

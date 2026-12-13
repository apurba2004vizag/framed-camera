package com.framed.camera.ui.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.framed.camera.camera.ManualExposureState
import kotlin.math.roundToInt

private val ISO_OPTIONS = listOf(100, 200, 400, 800, 1600, 3200)
private val SHUTTER_OPTIONS_NS = listOf(
    1_000_000L to "1/1000",
    2_000_000L to "1/500",
    4_000_000L to "1/250",
    8_000_000L to "1/125",
    16_666_667L to "1/60",
    33_333_333L to "1/30"
)

@Composable
fun ManualControlsSheet(
    state: ManualExposureState,
    onUpdate: ((ManualExposureState) -> ManualExposureState) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.82f), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (state.isManual) "Manual ISO / Shutter" else "Auto Exposure (EV)",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White
            )
            Switch(
                checked = state.isManual,
                onCheckedChange = { manual -> onUpdate { it.copy(isManual = manual) } }
            )
        }

        if (!state.isManual) {
            val minEv = state.exposureCompensationRange.first.toFloat()
            val maxEv = state.exposureCompensationRange.last.toFloat()
            Text(
                text = "Exposure Bias: ${state.exposureCompensationIndex}",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.8f)
            )
            Slider(
                value = state.exposureCompensationIndex.toFloat(),
                onValueChange = { v ->
                    onUpdate { it.copy(exposureCompensationIndex = v.roundToInt()) }
                },
                valueRange = minEv..maxEv.coerceAtLeast(minEv + 1f)
            )
        } else {
            Text(
                text = "ISO ${state.iso}",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.8f)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ISO_OPTIONS.forEach { iso ->
                    FilterChip(
                        selected = state.iso == iso,
                        onClick = { onUpdate { it.copy(iso = iso) } },
                        label = { Text("$iso") }
                    )
                }
            }

            val currentLabel = SHUTTER_OPTIONS_NS.firstOrNull { it.first == state.shutterSpeedNs }?.second
                ?: "1/125"
            Text(
                text = "Shutter $currentLabel",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.8f)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SHUTTER_OPTIONS_NS.forEach { (ns, label) ->
                    FilterChip(
                        selected = state.shutterSpeedNs == ns,
                        onClick = { onUpdate { it.copy(shutterSpeedNs = ns) } },
                        label = { Text(label) }
                    )
                }
            }
        }
    }
}

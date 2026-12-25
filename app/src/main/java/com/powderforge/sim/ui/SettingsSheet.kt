package com.powderforge.sim.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.powderforge.sim.model.GridResolution
import com.powderforge.sim.model.SimulationSettings
import com.powderforge.sim.ui.theme.ForgeAccent
import com.powderforge.sim.ui.theme.ForgeBorder
import com.powderforge.sim.ui.theme.ForgeSurfaceSolid
import com.powderforge.sim.ui.theme.ForgeTextPrimary
import com.powderforge.sim.ui.theme.ForgeTextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    settings: SimulationSettings,
    onSettingsChange: (SimulationSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ForgeSurfaceSolid,
        contentColor = ForgeTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text(
                text = "Simulation Settings",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = ForgeTextPrimary
            )

            // Grid Resolution selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Grid Resolution (resets canvas)",
                    fontSize = 13.sp,
                    color = ForgeTextSecondary,
                    fontWeight = FontWeight.Medium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GridResolution.entries.forEach { res ->
                        val selected = settings.resolution == res
                        Surface(
                            color = if (selected) ForgeAccent.copy(alpha = 0.2f) else Color(0xFF1A2333),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (selected) ForgeAccent else ForgeBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSettingsChange(settings.copy(resolution = res)) }
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = res.label,
                                    color = if (selected) ForgeAccent else ForgeTextPrimary,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${res.cellCount / 1000}k cells",
                                    color = ForgeTextSecondary,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }

            // Simulation Speed 1x - 4x
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Simulation Speed",
                    fontSize = 13.sp,
                    color = ForgeTextSecondary,
                    fontWeight = FontWeight.Medium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    (1..4).forEach { speed ->
                        val selected = settings.simSpeed == speed
                        Surface(
                            color = if (selected) ForgeAccent.copy(alpha = 0.2f) else Color(0xFF1A2333),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (selected) ForgeAccent else ForgeBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSettingsChange(settings.copy(simSpeed = speed)) }
                        ) {
                            Text(
                                text = "${speed}×",
                                color = if (selected) ForgeAccent else ForgeTextPrimary,
                                fontSize = 13.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp)
                            )
                        }
                    }
                }
            }

            // Gravity toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Gravity",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = ForgeTextPrimary
                    )
                    Text(
                        text = "Toggle downward pull & gas buoyancy",
                        fontSize = 11.sp,
                        color = ForgeTextSecondary
                    )
                }
                Switch(
                    checked = settings.gravityEnabled,
                    onCheckedChange = { onSettingsChange(settings.copy(gravityEnabled = it)) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ForgeAccent,
                        checkedTrackColor = ForgeAccent.copy(alpha = 0.35f)
                    )
                )
            }

            // Gesture hint footer
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "1-finger drag: Draw · 2-finger pinch/drag: Zoom & Pan · Active tool: ${settings.selectedItem.displayName} — ${settings.selectedItem.description}",
                fontSize = 11.sp,
                color = ForgeTextSecondary
            )
        }
    }
}

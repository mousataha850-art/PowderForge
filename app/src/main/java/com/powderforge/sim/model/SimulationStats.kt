package com.powderforge.sim.model

import androidx.compose.ui.graphics.Color

data class CursorInspection(
    val elementName: String = "Empty",
    val swatchColor: Color = Color(0xFF475569),
    val temperatureC: Float = 22.0f,
    val gridX: Int = 0,
    val gridY: Int = 0,
    val valid: Boolean = false
)

data class SimulationStats(
    val fps: Int = 0,
    val activeParticles: Int = 0,
    val inspection: CursorInspection = CursorInspection()
)

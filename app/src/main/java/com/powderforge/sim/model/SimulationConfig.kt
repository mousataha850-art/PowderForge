package com.powderforge.sim.model

enum class GridResolution(val width: Int, val height: Int, val label: String) {
    LOW_640x360(640, 360, "640 × 360"),
    MEDIUM_960x540(960, 540, "960 × 540"),
    HIGH_1280x720(1280, 720, "1280 × 720");

    val cellCount: Int get() = width * height
}

enum class BrushShape(val shaderValue: Int, val label: String) {
    CIRCLE(0, "Circle"),
    SQUARE(1, "Square"),
    SPRAY(2, "Spray")
}

enum class ViewMode(val shaderValue: Int, val label: String) {
    NORMAL(0, "Normal"),
    THERMAL(1, "Thermal")
}

data class SimulationSettings(
    val resolution: GridResolution = GridResolution.MEDIUM_960x540,
    val gravityEnabled: Boolean = true,
    val simSpeed: Int = 2,
    val replaceMode: Boolean = false,
    val viewMode: ViewMode = ViewMode.NORMAL,
    val brushSize: Int = 10,
    val brushShape: BrushShape = BrushShape.CIRCLE,
    val selectedItem: ElementItem = ElementItem.SAND,
    val isPaused: Boolean = false
)

package com.powderforge.sim.engine

import com.powderforge.sim.model.SimulationSettings
import com.powderforge.sim.model.SimulationStats
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

data class BrushStroke(
    val prevX: Float,
    val prevY: Float,
    val currX: Float,
    val currY: Float,
    val radius: Float,
    val shape: Int,
    val toolMode: Int,
    val elementId: Int,
    val replaceMode: Boolean
)

/**
 * Lock-free bridge between Compose UI thread and OpenGL ES GLThread.
 */
class SimulationStateBridge(
    initialSettings: SimulationSettings = SimulationSettings()
) {
    val camera = CameraController()
    val strokeQueue = ConcurrentLinkedQueue<BrushStroke>()
    val settings = AtomicReference(initialSettings)

    val clearRequested = AtomicBoolean(false)
    val singleStepRequested = AtomicBoolean(false)

    val inspectX = AtomicInteger(initialSettings.resolution.width / 2)
    val inspectY = AtomicInteger(initialSettings.resolution.height / 2)

    @Volatile var brushPreviewActive: Boolean = false
    @Volatile var brushPreviewX: Float = 0f
    @Volatile var brushPreviewY: Float = 0f

    @Volatile var onStatsUpdated: ((SimulationStats) -> Unit)? = null

    fun enqueueStroke(stroke: BrushStroke) {
        strokeQueue.offer(stroke)
    }

    fun updateInspectCoord(gx: Float, gy: Float) {
        val res = settings.get().resolution
        inspectX.set(gx.toInt().coerceIn(0, res.width - 1))
        inspectY.set(gy.toInt().coerceIn(0, res.height - 1))
    }

    fun updateBrushPreview(active: Boolean, gx: Float = 0f, gy: Float = 0f) {
        brushPreviewActive = active
        brushPreviewX = gx
        brushPreviewY = gy
    }

    fun requestClear() {
        clearRequested.set(true)
    }

    fun requestSingleStep() {
        singleStepRequested.set(true)
    }
}

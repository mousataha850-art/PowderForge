package com.powderforge.sim.engine

import kotlin.math.abs

/**
 * Thread-safe camera transform controller mapping screen pixels <-> simulation grid coordinates.
 * Aspect-fits the simulation grid into the viewport with hardware zoom [1x..12x] and clamped pan.
 */
class CameraController {
    companion object {
        const val MIN_ZOOM = 1f
        const val MAX_ZOOM = 12f
    }

    data class CameraSnapshot(
        val centerX: Float,
        val centerY: Float,
        val fitScaleX: Float,
        val fitScaleY: Float,
        val zoom: Float,
        val gridW: Int,
        val gridH: Int
    )

    @Volatile private var viewportW: Float = 1080f
    @Volatile private var viewportH: Float = 1920f
    @Volatile private var gridW: Int = 960
    @Volatile private var gridH: Int = 540
    @Volatile private var centerX: Float = 0.5f
    @Volatile private var centerY: Float = 0.5f
    @Volatile private var zoom: Float = 1f

    private val lock = Any()

    fun setViewportSize(width: Int, height: Int) {
        synchronized(lock) {
            viewportW = width.coerceAtLeast(1).toFloat()
            viewportH = height.coerceAtLeast(1).toFloat()
            clampCenterLocked()
        }
    }

    fun setGridSize(width: Int, height: Int) {
        synchronized(lock) {
            gridW = width.coerceAtLeast(1)
            gridH = height.coerceAtLeast(1)
            clampCenterLocked()
        }
    }

    fun reset() {
        synchronized(lock) {
            centerX = 0.5f
            centerY = 0.5f
            zoom = 1f
        }
    }

    fun isTransformed(): Boolean = synchronized(lock) {
        zoom > 1.01f || abs(centerX - 0.5f) > 0.002f || abs(centerY - 0.5f) > 0.002f
    }

    fun getSnapshot(): CameraSnapshot = synchronized(lock) {
        val (fx, fy) = fitScaleLocked()
        CameraSnapshot(centerX, centerY, fx, fy, zoom, gridW, gridH)
    }

    /**
     * Converts a screen-space coordinate (pixels, top-left origin) to grid-space cell coordinates.
     * Matches render.frag: gridUv = center + (screenUv - 0.5) / (fitScale * zoom)
     */
    fun screenToGrid(screenX: Float, screenY: Float): Pair<Float, Float> = synchronized(lock) {
        val (fx, fy) = fitScaleLocked()
        val suvX = screenX / viewportW
        val suvY = screenY / viewportH
        val gUvX = centerX + (suvX - 0.5f) / (fx * zoom)
        val gUvY = centerY + (suvY - 0.5f) / (fy * zoom)
        Pair(gUvX * gridW, gUvY * gridH)
    }

    /**
     * Inverse of screenToGrid: converts grid-space cell coordinates to screen pixels.
     */
    fun gridToScreen(gridX: Float, gridY: Float): Pair<Float, Float> = synchronized(lock) {
        val (fx, fy) = fitScaleLocked()
        val gUvX = gridX / gridW
        val gUvY = gridY / gridH
        val suvX = (gUvX - centerX) * (fx * zoom) + 0.5f
        val suvY = (gUvY - centerY) * (fy * zoom) + 0.5f
        Pair(suvX * viewportW, suvY * viewportH)
    }

    /**
     * Applies simultaneous pinch-zoom anchored at (centroidX, centroidY) and 2-finger pan.
     */
    fun applyPinchAndPan(
        centroidX: Float,
        centroidY: Float,
        zoomFactor: Float,
        panDx: Float,
        panDy: Float
    ) {
        synchronized(lock) {
            val (fx, fy) = fitScaleLocked()
            val prevCentroidSuvX = (centroidX - panDx) / viewportW
            val prevCentroidSuvY = (centroidY - panDy) / viewportH
            val anchorGridUvX = centerX + (prevCentroidSuvX - 0.5f) / (fx * zoom)
            val anchorGridUvY = centerY + (prevCentroidSuvY - 0.5f) / (fy * zoom)

            zoom = (zoom * zoomFactor).coerceIn(MIN_ZOOM, MAX_ZOOM)

            val newCentroidSuvX = centroidX / viewportW
            val newCentroidSuvY = centroidY / viewportH
            centerX = anchorGridUvX - (newCentroidSuvX - 0.5f) / (fx * zoom)
            centerY = anchorGridUvY - (newCentroidSuvY - 0.5f) / (fy * zoom)

            clampCenterLocked()
        }
    }

    /**
     * Aspect-fit scale factor for mapping viewport UV to grid UV while preserving square cells.
     */
    private fun fitScaleLocked(): Pair<Float, Float> {
        val viewAspect = viewportW / viewportH
        val gridAspect = gridW.toFloat() / gridH.toFloat()
        return if (viewAspect > gridAspect) {
            // Viewport is wider than grid -> fit height, pillarbox sides
            Pair(viewAspect / gridAspect, 1f)
        } else {
            // Viewport is taller than grid -> fit width, letterbox top/bottom
            Pair(1f, gridAspect / viewAspect)
        }
    }

    private fun clampCenterLocked() {
        val (fx, fy) = fitScaleLocked()
        val halfVisibleX = 0.5f / (fx * zoom)
        val halfVisibleY = 0.5f / (fy * zoom)

        centerX = if (halfVisibleX >= 0.5f) {
            0.5f
        } else {
            centerX.coerceIn(halfVisibleX * 0.6f, 1f - halfVisibleX * 0.6f)
        }

        centerY = if (halfVisibleY >= 0.5f) {
            0.5f
        } else {
            centerY.coerceIn(halfVisibleY * 0.6f, 1f - halfVisibleY * 0.6f)
        }
    }
}

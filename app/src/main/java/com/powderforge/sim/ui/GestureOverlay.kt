package com.powderforge.sim.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import com.powderforge.sim.engine.BrushStroke
import com.powderforge.sim.engine.SimulationStateBridge
import kotlin.math.hypot

/**
 * Multi-touch gesture handler for the simulation canvas:
 *  - 1-finger drag: capsule-interpolated drawing after a short palm/pinch disambiguation window.
 *  - 2-finger pinch & drag: smooth hardware-accelerated zoom (1x..12x) and pan.
 *  - Cleanly cancels accidental strokes when transitioning 1 finger -> 2 fingers.
 */
fun Modifier.powderCanvasGestures(
    bridge: SimulationStateBridge,
    onCameraTransformedChanged: (Boolean) -> Unit
): Modifier = pointerInput(bridge) {
    val disambiguationSlopPx = 10f
    val disambiguationDelayMs = 38L

    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val downTimeMs = down.uptimeMillis
        val downPos = down.position

        var inMultiTouch = false
        var drawingStarted = false
        var prevGridX = 0f
        var prevGridY = 0f
        var lastCentroid = Offset.Zero
        var hasCentroid = false

        val (downGx, downGy) = bridge.camera.screenToGrid(downPos.x, downPos.y)
        bridge.updateInspectCoord(downGx, downGy)

        fun emitStroke(fromX: Float, fromY: Float, toX: Float, toY: Float) {
            val s = bridge.settings.get()
            bridge.enqueueStroke(
                BrushStroke(
                    prevX = fromX,
                    prevY = fromY,
                    currX = toX,
                    currY = toY,
                    radius = s.brushSize.toFloat(),
                    shape = s.brushShape.shaderValue,
                    toolMode = s.selectedItem.toolMode,
                    elementId = s.selectedItem.id,
                    replaceMode = s.replaceMode
                )
            )
            bridge.updateInspectCoord(toX, toY)
            bridge.updateBrushPreview(true, toX, toY)
        }

        while (true) {
            val event = awaitPointerEvent()
            val pressed = event.changes.filter { it.pressed }
            if (pressed.isEmpty()) {
                // Single quick tap draws a dot cleanly if it never turned into multi-touch
                if (!inMultiTouch && !drawingStarted) {
                    emitStroke(downGx, downGy, downGx, downGy)
                }
                bridge.updateBrushPreview(false)
                break
            }

            if (pressed.size >= 2) {
                // Transition to 2-finger pinch & pan: cancel drawing cleanly until all fingers lift
                inMultiTouch = true
                drawingStarted = false
                bridge.updateBrushPreview(false)

                val zoom = event.calculateZoom()
                val pan = event.calculatePan()
                val centroid = event.calculateCentroid(useCurrent = true)
                if (centroid != Offset.Unspecified) {
                    if (hasCentroid) {
                        bridge.camera.applyPinchAndPan(
                            centroidX = centroid.x,
                            centroidY = centroid.y,
                            zoomFactor = zoom,
                            panDx = pan.x,
                            panDy = pan.y
                        )
                        onCameraTransformedChanged(bridge.camera.isTransformed())
                    }
                    lastCentroid = centroid
                    hasCentroid = true
                }
                pressed.forEach { it.consume() }
            } else if (!inMultiTouch) {
                val p = pressed[0]
                val currPos = p.position
                val (gx, gy) = bridge.camera.screenToGrid(currPos.x, currPos.y)
                bridge.updateInspectCoord(gx, gy)

                val elapsed = p.uptimeMillis - downTimeMs
                val moved = hypot(currPos.x - downPos.x, currPos.y - downPos.y)

                if (!drawingStarted) {
                    if (elapsed >= disambiguationDelayMs || moved >= disambiguationSlopPx) {
                        drawingStarted = true
                        emitStroke(downGx, downGy, gx, gy)
                        prevGridX = gx
                        prevGridY = gy
                    }
                } else {
                    emitStroke(prevGridX, prevGridY, gx, gy)
                    prevGridX = gx
                    prevGridY = gy
                }
                p.consume()
            } else {
                // Stay locked out from drawing while returning from 2 fingers -> 1 finger
                hasCentroid = false
                pressed.forEach { it.consume() }
            }
        }
        // Keep last inspected coordinate visible, hide preview ring
        if (lastCentroid != Offset.Zero) {
            bridge.updateBrushPreview(false)
        }
    }
}

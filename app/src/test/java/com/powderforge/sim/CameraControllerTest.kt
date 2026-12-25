package com.powderforge.sim

import com.powderforge.sim.engine.CameraController
import com.powderforge.sim.model.ElementCategory
import com.powderforge.sim.model.ElementIds
import com.powderforge.sim.model.ElementItem
import com.powderforge.sim.model.ToolModes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraControllerTest {

    @Test
    fun screenAndGridTransformsAreBijectiveAtDefaultZoom() {
        val cam = CameraController()
        cam.setViewportSize(1080, 2400)
        cam.setGridSize(960, 540)

        val (gx, gy) = cam.screenToGrid(540f, 1200f)
        assertEquals(480f, gx, 0.5f)
        assertEquals(270f, gy, 0.5f)

        val (sx, sy) = cam.gridToScreen(123f, 412f)
        val (gx2, gy2) = cam.screenToGrid(sx, sy)
        assertEquals(123f, gx2, 0.01f)
        assertEquals(412f, gy2, 0.01f)
        assertFalse(cam.isTransformed())
    }

    @Test
    fun pinchZoomAnchorsCentroidAndClampsBounds() {
        val cam = CameraController()
        cam.setViewportSize(1920, 1080)
        cam.setGridSize(960, 540)

        val anchorScreenX = 640f
        val anchorScreenY = 360f
        val (beforeGx, beforeGy) = cam.screenToGrid(anchorScreenX, anchorScreenY)

        cam.applyPinchAndPan(anchorScreenX, anchorScreenY, zoomFactor = 3.0f, panDx = 0f, panDy = 0f)
        assertTrue(cam.isTransformed())

        val (afterGx, afterGy) = cam.screenToGrid(anchorScreenX, anchorScreenY)
        assertEquals(beforeGx, afterGx, 0.5f)
        assertEquals(beforeGy, afterGy, 0.5f)

        // Zoom clamping max 12x
        cam.applyPinchAndPan(960f, 540f, zoomFactor = 100f, panDx = 0f, panDy = 0f)
        assertEquals(CameraController.MAX_ZOOM, cam.getSnapshot().zoom, 0.001f)

        cam.reset()
        assertFalse(cam.isTransformed())
        assertEquals(1f, cam.getSnapshot().zoom, 0.001f)
    }

    @Test
    fun elementCatalogHasUniqueIdsAndAllFiveCategories() {
        assertEquals(5, ElementCategory.entries.size)
        val drawIds = ElementItem.entries.filter { it.toolMode == ToolModes.DRAW }.map { it.id }
        assertEquals(drawIds.size, drawIds.toSet().size)
        assertTrue(drawIds.all { it > 0 })
        assertEquals(
            "Saltwater (Brine)",
            ElementItem.displayNameForCell(ElementIds.WATER, ElementIds.FLAG_BRINE)
        )
        assertEquals(
            "Water",
            ElementItem.displayNameForCell(ElementIds.WATER, 0)
        )
    }
}

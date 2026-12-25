package com.powderforge.sim.engine

import android.content.Context
import android.opengl.GLES31
import android.opengl.GLSurfaceView
import android.os.SystemClock
import android.util.Log
import com.powderforge.sim.model.CursorInspection
import com.powderforge.sim.model.ElementItem
import com.powderforge.sim.model.SimulationStats
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * OpenGL ES 3.1 compute-shader renderer for PowderForge.
 *
 * Frame pipeline:
 *  1. Apply pending resolution resize / clear command.
 *  2. Drain brush strokes -> brush_input.comp + memory barrier.
 *  3. Run N sim ticks:
 *       - sim_physics.comp Pass A (Margolus 2x2 offset) + memory barrier
 *       - sim_physics.comp Pass B (complementary offset) + memory barrier
 *       - sim_heat.comp (ping-pong diffusion, transitions, stats) + memory barrier
 *       - Swap ping-pong SSBO indices
 *  4. render_prepare.comp (active SSBO -> RGBA8 image2D) + texture/image barrier.
 *  5. Full-screen quad draw (render.vert / render.frag) with camera pan/zoom & brush ring.
 *  6. Throttled lightweight readback (activeParticles + inspected cell).
 */
class PowderGlRenderer(
    private val context: Context,
    private val bridge: SimulationStateBridge
) : GLSurfaceView.Renderer {

    companion object {
        private const val TAG = "PowderGlRenderer"
        private const val WORKGROUP_SIZE = 16
        private const val STATS_READBACK_INTERVAL_FRAMES = 8

        // Margolus 2x2 neighborhood offsets cycling across pairs of steps
        private val MARGOLUS_OFFSET_X = intArrayOf(0, 1, 1, 0)
        private val MARGOLUS_OFFSET_Y = intArrayOf(0, 1, 0, 1)
    }

    private val buffers = GpuSimulationBuffers()

    private var brushProgram = 0
    private var physicsProgram = 0
    private var heatProgram = 0
    private var renderPrepareProgram = 0
    private var displayProgram = 0

    // Uniform locations: brush_input.comp
    private var uBrushGridSize = -1
    private var uBrushBBoxMin = -1
    private var uBrushPrevPos = -1
    private var uBrushCurrPos = -1
    private var uBrushRadius = -1
    private var uBrushShape = -1
    private var uBrushToolMode = -1
    private var uBrushElementId = -1
    private var uBrushReplaceMode = -1
    private var uBrushFrame = -1

    // Uniform locations: sim_physics.comp
    private var uPhysGridSize = -1
    private var uPhysOffset = -1
    private var uPhysFrame = -1
    private var uPhysGravity = -1

    // Uniform locations: sim_heat.comp
    private var uHeatGridSize = -1
    private var uHeatFrame = -1
    private var uHeatInspectCoord = -1

    // Uniform locations: render_prepare.comp
    private var uPrepGridSize = -1
    private var uPrepViewMode = -1
    private var uPrepTime = -1

    // Uniform locations: render.frag
    private var uDispGridTex = -1
    private var uDispCameraCenter = -1
    private var uDispFitScale = -1
    private var uDispZoom = -1
    private var uDispGridSize = -1
    private var uDispBrushPos = -1
    private var uDispBrushRadius = -1
    private var uDispBrushShape = -1
    private var uDispBrushActive = -1

    private var frameCounter = 0L
    private var simStepCounter = 0L
    private var startTimeMs = 0L

    private var fpsFrameCount = 0
    private var fpsWindowStartMs = 0L
    private var currentFps = 0
    private var lastActiveParticles = 0

    private var viewportWidth = 1
    private var viewportHeight = 1
    private var forceReadback = true

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        val glVersion = GLES31.glGetString(GLES31.GL_VERSION)
        Log.i(TAG, "EGL/GLES created: $glVersion")

        GLES31.glClearColor(0.024f, 0.031f, 0.047f, 1.0f)
        GLES31.glDisable(GLES31.GL_DEPTH_TEST)
        GLES31.glDisable(GLES31.GL_BLEND)

        val assets = context.assets
        brushProgram = ShaderLoader.loadComputeProgram(assets, "brush_input.comp")
        physicsProgram = ShaderLoader.loadComputeProgram(assets, "sim_physics.comp")
        heatProgram = ShaderLoader.loadComputeProgram(assets, "sim_heat.comp")
        renderPrepareProgram = ShaderLoader.loadComputeProgram(assets, "render_prepare.comp")
        displayProgram = ShaderLoader.loadGraphicsProgram(assets, "render.vert", "render.frag")

        cacheUniformLocations()

        buffers.initQuad()
        val initialRes = bridge.settings.get().resolution
        buffers.allocateGrid(initialRes.width, initialRes.height)
        bridge.camera.setGridSize(initialRes.width, initialRes.height)

        startTimeMs = SystemClock.elapsedRealtime()
        fpsWindowStartMs = startTimeMs
        fpsFrameCount = 0
        frameCounter = 0L
        simStepCounter = 0L
        forceReadback = true
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportWidth = width.coerceAtLeast(1)
        viewportHeight = height.coerceAtLeast(1)
        GLES31.glViewport(0, 0, viewportWidth, viewportHeight)
        bridge.camera.setViewportSize(viewportWidth, viewportHeight)
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowMs = SystemClock.elapsedRealtime()
        frameCounter++
        fpsFrameCount++
        val elapsedFpsMs = nowMs - fpsWindowStartMs
        if (elapsedFpsMs >= 500L) {
            currentFps = ((fpsFrameCount * 1000L) / elapsedFpsMs).toInt()
            fpsFrameCount = 0
            fpsWindowStartMs = nowMs
        }

        val settings = bridge.settings.get()
        val targetRes = settings.resolution

        // 1. Handle resolution switch
        if (targetRes.width != buffers.gridWidth || targetRes.height != buffers.gridHeight) {
            buffers.allocateGrid(targetRes.width, targetRes.height)
            bridge.camera.setGridSize(targetRes.width, targetRes.height)
            bridge.camera.reset()
            lastActiveParticles = 0
            forceReadback = true
        }

        // 2. Handle clear request
        if (bridge.clearRequested.getAndSet(false)) {
            buffers.clearGrid()
            lastActiveParticles = 0
            forceReadback = true
        }

        val gw = buffers.gridWidth
        val gh = buffers.gridHeight

        // 3. Drain queued touch brush strokes directly onto active SSBO
        var drewStroke = false
        while (true) {
            val stroke = bridge.strokeQueue.poll() ?: break
            dispatchBrushStroke(stroke, gw, gh)
            drewStroke = true
        }
        if (drewStroke) {
            forceReadback = true
        }

        // 4. Simulation steps
        val singleStep = bridge.singleStepRequested.getAndSet(false)
        val stepsToRun = when {
            !settings.isPaused -> settings.simSpeed.coerceIn(1, 4)
            singleStep -> 1
            else -> 0
        }

        val readbackDue = forceReadback || (frameCounter % STATS_READBACK_INTERVAL_FRAMES == 0L)
        val inspectX = bridge.inspectX.get().coerceIn(0, gw - 1)
        val inspectY = bridge.inspectY.get().coerceIn(0, gh - 1)

        if (stepsToRun > 0) {
            val physBlocksX = (gw + 2) / 2
            val physBlocksY = (gh + 2) / 2
            val physGroupsX = ceilDiv(physBlocksX, WORKGROUP_SIZE)
            val physGroupsY = ceilDiv(physBlocksY, WORKGROUP_SIZE)
            val fullGroupsX = ceilDiv(gw, WORKGROUP_SIZE)
            val fullGroupsY = ceilDiv(gh, WORKGROUP_SIZE)

            for (step in 0 until stepsToRun) {
                val isLastStep = (step == stepsToRun - 1)
                if (isLastStep && readbackDue) {
                    buffers.resetActiveParticleCounter()
                }

                // Choose complementary offset pair & randomize order per step
                val pairBase = ((simStepCounter and 1L).toInt()) * 2
                val reverseOrder = ((simStepCounter and 2L) != 0L)
                val offA = if (reverseOrder) pairBase + 1 else pairBase
                val offB = if (reverseOrder) pairBase else pairBase + 1

                // Margolus Physics Pass A
                dispatchPhysicsPass(
                    gw, gh,
                    MARGOLUS_OFFSET_X[offA], MARGOLUS_OFFSET_Y[offA],
                    (simStepCounter * 2L).toInt(),
                    settings.gravityEnabled,
                    physGroupsX, physGroupsY
                )

                // Margolus Physics Pass B
                dispatchPhysicsPass(
                    gw, gh,
                    MARGOLUS_OFFSET_X[offB], MARGOLUS_OFFSET_Y[offB],
                    (simStepCounter * 2L + 1L).toInt(),
                    settings.gravityEnabled,
                    physGroupsX, physGroupsY
                )

                // Ping-pong thermal diffusion + phase transitions + particle count
                GLES31.glUseProgram(heatProgram)
                GLES31.glBindBufferBase(GLES31.GL_SHADER_STORAGE_BUFFER, GpuSimulationBuffers.BINDING_GRID_IN, buffers.activeSsbo())
                GLES31.glBindBufferBase(GLES31.GL_SHADER_STORAGE_BUFFER, GpuSimulationBuffers.BINDING_GRID_OUT, buffers.inactiveSsbo())
                GLES31.glBindBufferBase(GLES31.GL_SHADER_STORAGE_BUFFER, GpuSimulationBuffers.BINDING_STATS, buffers.statsSsbo)
                GLES31.glUniform2i(uHeatGridSize, gw, gh)
                GLES31.glUniform1ui(uHeatFrame, simStepCounter.toInt())
                GLES31.glUniform2i(uHeatInspectCoord, inspectX, inspectY)
                GLES31.glDispatchCompute(fullGroupsX, fullGroupsY, 1)
                GLES31.glMemoryBarrier(
                    GLES31.GL_SHADER_STORAGE_BARRIER_BIT or GLES31.GL_BUFFER_UPDATE_BARRIER_BIT
                )

                buffers.swapBuffers()
                simStepCounter++
            }
        }

        // 5. Render prepare compute pass (SSBO -> RGBA8 image2D)
        val prepGroupsX = ceilDiv(gw, WORKGROUP_SIZE)
        val prepGroupsY = ceilDiv(gh, WORKGROUP_SIZE)
        val timeSec = (nowMs - startTimeMs) * 0.001f

        GLES31.glUseProgram(renderPrepareProgram)
        GLES31.glBindBufferBase(GLES31.GL_SHADER_STORAGE_BUFFER, GpuSimulationBuffers.BINDING_GRID_IN, buffers.activeSsbo())
        GLES31.glBindImageTexture(
            0,
            buffers.displayTex,
            0,
            false,
            0,
            GLES31.GL_WRITE_ONLY,
            GLES31.GL_RGBA8
        )
        GLES31.glUniform2i(uPrepGridSize, gw, gh)
        GLES31.glUniform1i(uPrepViewMode, settings.viewMode.shaderValue)
        GLES31.glUniform1f(uPrepTime, timeSec)
        GLES31.glDispatchCompute(prepGroupsX, prepGroupsY, 1)
        GLES31.glMemoryBarrier(
            GLES31.GL_TEXTURE_FETCH_BARRIER_BIT or GLES31.GL_SHADER_IMAGE_ACCESS_BARRIER_BIT
        )

        // 6. Draw full-screen quad with camera pan/zoom & brush ring
        val cam = bridge.camera.getSnapshot()
        GLES31.glBindFramebuffer(GLES31.GL_FRAMEBUFFER, 0)
        GLES31.glViewport(0, 0, viewportWidth, viewportHeight)
        GLES31.glClear(GLES31.GL_COLOR_BUFFER_BIT)

        GLES31.glUseProgram(displayProgram)
        GLES31.glActiveTexture(GLES31.GL_TEXTURE0)
        GLES31.glBindTexture(GLES31.GL_TEXTURE_2D, buffers.displayTex)
        GLES31.glUniform1i(uDispGridTex, 0)
        GLES31.glUniform2f(uDispCameraCenter, cam.centerX, cam.centerY)
        GLES31.glUniform2f(uDispFitScale, cam.fitScaleX, cam.fitScaleY)
        GLES31.glUniform1f(uDispZoom, cam.zoom)
        GLES31.glUniform2f(uDispGridSize, gw.toFloat(), gh.toFloat())
        GLES31.glUniform2f(uDispBrushPos, bridge.brushPreviewX, bridge.brushPreviewY)
        GLES31.glUniform1f(uDispBrushRadius, settings.brushSize.toFloat())
        GLES31.glUniform1i(uDispBrushShape, settings.brushShape.shaderValue)
        GLES31.glUniform1i(uDispBrushActive, if (bridge.brushPreviewActive) 1 else 0)

        GLES31.glBindVertexArray(buffers.quadVao)
        GLES31.glDrawArrays(GLES31.GL_TRIANGLE_STRIP, 0, 4)
        GLES31.glBindVertexArray(0)

        // 7. Throttled lightweight readback for FPS / particle count / cursor inspector
        if (readbackDue) {
            forceReadback = false
            performStatsReadback(gw, gh, inspectX, inspectY, stepsToRun > 0)
        }
    }

    private fun dispatchBrushStroke(stroke: BrushStroke, gw: Int, gh: Int) {
        val pad = stroke.radius + 2f
        val minX = max(0, floor(min(stroke.prevX, stroke.currX) - pad).toInt())
        val minY = max(0, floor(min(stroke.prevY, stroke.currY) - pad).toInt())
        val maxX = min(gw - 1, ceil(max(stroke.prevX, stroke.currX) + pad).toInt())
        val maxY = min(gh - 1, ceil(max(stroke.prevY, stroke.currY) + pad).toInt())
        if (maxX < minX || maxY < minY) return

        val groupsX = ceilDiv(maxX - minX + 1, WORKGROUP_SIZE)
        val groupsY = ceilDiv(maxY - minY + 1, WORKGROUP_SIZE)

        GLES31.glUseProgram(brushProgram)
        GLES31.glBindBufferBase(GLES31.GL_SHADER_STORAGE_BUFFER, GpuSimulationBuffers.BINDING_GRID_IN, buffers.activeSsbo())
        GLES31.glUniform2i(uBrushGridSize, gw, gh)
        GLES31.glUniform2i(uBrushBBoxMin, minX, minY)
        GLES31.glUniform2f(uBrushPrevPos, stroke.prevX, stroke.prevY)
        GLES31.glUniform2f(uBrushCurrPos, stroke.currX, stroke.currY)
        GLES31.glUniform1f(uBrushRadius, stroke.radius)
        GLES31.glUniform1i(uBrushShape, stroke.shape)
        GLES31.glUniform1i(uBrushToolMode, stroke.toolMode)
        GLES31.glUniform1ui(uBrushElementId, stroke.elementId)
        GLES31.glUniform1i(uBrushReplaceMode, if (stroke.replaceMode) 1 else 0)
        GLES31.glUniform1ui(uBrushFrame, frameCounter.toInt())

        GLES31.glDispatchCompute(groupsX, groupsY, 1)
        GLES31.glMemoryBarrier(GLES31.GL_SHADER_STORAGE_BARRIER_BIT)
    }

    private fun dispatchPhysicsPass(
        gw: Int,
        gh: Int,
        offsetX: Int,
        offsetY: Int,
        frameSeed: Int,
        gravityEnabled: Boolean,
        groupsX: Int,
        groupsY: Int
    ) {
        GLES31.glUseProgram(physicsProgram)
        GLES31.glBindBufferBase(GLES31.GL_SHADER_STORAGE_BUFFER, GpuSimulationBuffers.BINDING_GRID_IN, buffers.activeSsbo())
        GLES31.glUniform2i(uPhysGridSize, gw, gh)
        GLES31.glUniform2i(uPhysOffset, offsetX, offsetY)
        GLES31.glUniform1ui(uPhysFrame, frameSeed)
        GLES31.glUniform1i(uPhysGravity, if (gravityEnabled) 1 else 0)
        GLES31.glDispatchCompute(groupsX, groupsY, 1)
        GLES31.glMemoryBarrier(GLES31.GL_SHADER_STORAGE_BARRIER_BIT)
    }

    private fun performStatsReadback(
        gw: Int,
        gh: Int,
        inspectX: Int,
        inspectY: Int,
        readActiveCountFromStats: Boolean
    ) {
        var activeCount = lastActiveParticles
        if (readActiveCountFromStats) {
            GLES31.glBindBuffer(GLES31.GL_SHADER_STORAGE_BUFFER, buffers.statsSsbo)
            val buf = GLES31.glMapBufferRange(
                GLES31.GL_SHADER_STORAGE_BUFFER,
                0,
                4,
                GLES31.GL_MAP_READ_BIT
            ) as? ByteBuffer
            if (buf != null) {
                buf.order(ByteOrder.nativeOrder())
                activeCount = buf.int
                lastActiveParticles = activeCount
                GLES31.glUnmapBuffer(GLES31.GL_SHADER_STORAGE_BUFFER)
            }
        }

        // Read live inspected cell directly from active SSBO so inspection stays fresh even when paused
        val offsetBytes = (inspectY * gw + inspectX) * GpuSimulationBuffers.BYTES_PER_CELL
        GLES31.glBindBuffer(GLES31.GL_SHADER_STORAGE_BUFFER, buffers.activeSsbo())
        val cellBuf = GLES31.glMapBufferRange(
            GLES31.GL_SHADER_STORAGE_BUFFER,
            offsetBytes,
            GpuSimulationBuffers.BYTES_PER_CELL,
            GLES31.GL_MAP_READ_BIT
        ) as? ByteBuffer

        var inspection = CursorInspection(gridX = inspectX, gridY = inspectY, valid = false)
        if (cellBuf != null) {
            cellBuf.order(ByteOrder.nativeOrder())
            val meta = cellBuf.int
            val tempBits = cellBuf.int
            cellBuf.int // life (unused in top bar)
            val flags = cellBuf.int
            GLES31.glUnmapBuffer(GLES31.GL_SHADER_STORAGE_BUFFER)

            val elemId = meta and 0xFF
            val tempC = java.lang.Float.intBitsToFloat(tempBits)
            inspection = CursorInspection(
                elementName = ElementItem.displayNameForCell(elemId, flags),
                swatchColor = ElementItem.swatchColorForCell(elemId, flags),
                temperatureC = if (tempC.isFinite()) tempC else GpuSimulationBuffers.AMBIENT_TEMP_C,
                gridX = inspectX,
                gridY = inspectY,
                valid = true
            )
        }
        GLES31.glBindBuffer(GLES31.GL_SHADER_STORAGE_BUFFER, 0)

        bridge.onStatsUpdated?.invoke(
            SimulationStats(
                fps = currentFps,
                activeParticles = activeCount.coerceAtLeast(0),
                inspection = inspection
            )
        )
    }

    private fun cacheUniformLocations() {
        uBrushGridSize = GLES31.glGetUniformLocation(brushProgram, "uGridSize")
        uBrushBBoxMin = GLES31.glGetUniformLocation(brushProgram, "uBBoxMin")
        uBrushPrevPos = GLES31.glGetUniformLocation(brushProgram, "uPrevPos")
        uBrushCurrPos = GLES31.glGetUniformLocation(brushProgram, "uCurrPos")
        uBrushRadius = GLES31.glGetUniformLocation(brushProgram, "uRadius")
        uBrushShape = GLES31.glGetUniformLocation(brushProgram, "uShape")
        uBrushToolMode = GLES31.glGetUniformLocation(brushProgram, "uToolMode")
        uBrushElementId = GLES31.glGetUniformLocation(brushProgram, "uElementId")
        uBrushReplaceMode = GLES31.glGetUniformLocation(brushProgram, "uReplaceMode")
        uBrushFrame = GLES31.glGetUniformLocation(brushProgram, "uFrame")

        uPhysGridSize = GLES31.glGetUniformLocation(physicsProgram, "uGridSize")
        uPhysOffset = GLES31.glGetUniformLocation(physicsProgram, "uOffset")
        uPhysFrame = GLES31.glGetUniformLocation(physicsProgram, "uFrame")
        uPhysGravity = GLES31.glGetUniformLocation(physicsProgram, "uGravityEnabled")

        uHeatGridSize = GLES31.glGetUniformLocation(heatProgram, "uGridSize")
        uHeatFrame = GLES31.glGetUniformLocation(heatProgram, "uFrame")
        uHeatInspectCoord = GLES31.glGetUniformLocation(heatProgram, "uInspectCoord")

        uPrepGridSize = GLES31.glGetUniformLocation(renderPrepareProgram, "uGridSize")
        uPrepViewMode = GLES31.glGetUniformLocation(renderPrepareProgram, "uViewMode")
        uPrepTime = GLES31.glGetUniformLocation(renderPrepareProgram, "uTime")

        uDispGridTex = GLES31.glGetUniformLocation(displayProgram, "uGridTex")
        uDispCameraCenter = GLES31.glGetUniformLocation(displayProgram, "uCameraCenter")
        uDispFitScale = GLES31.glGetUniformLocation(displayProgram, "uFitScale")
        uDispZoom = GLES31.glGetUniformLocation(displayProgram, "uZoom")
        uDispGridSize = GLES31.glGetUniformLocation(displayProgram, "uGridSize")
        uDispBrushPos = GLES31.glGetUniformLocation(displayProgram, "uBrushPos")
        uDispBrushRadius = GLES31.glGetUniformLocation(displayProgram, "uBrushRadius")
        uDispBrushShape = GLES31.glGetUniformLocation(displayProgram, "uBrushShape")
        uDispBrushActive = GLES31.glGetUniformLocation(displayProgram, "uBrushActive")
    }

    private fun ceilDiv(a: Int, b: Int): Int = (a + b - 1) / b
}

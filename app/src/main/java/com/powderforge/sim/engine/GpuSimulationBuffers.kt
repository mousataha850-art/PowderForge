package com.powderforge.sim.engine

import android.opengl.GLES31
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Owns GPU memory for the simulation grid (ping-pong SSBOs), stats SSBO,
 * immutable RGBA8 display texture, and full-screen quad VAO/VBO.
 *
 * Phase-2 Extension Hooks (already reserved in std430 binding layout):
 *  - BINDING_AIR_FIELD = 3       (vec4 velocity/pressure/divergence grid for Air.cpp simulation)
 *  - BINDING_ELECTRIC_FIELD = 4  (uint spark/conductance overlay buffer)
 *  - captureSnapshot() / restoreSnapshot() for offline Save/Load serialization
 */
class GpuSimulationBuffers {
    companion object {
        const val BYTES_PER_CELL = 16 // uvec4 (std430)
        const val STATS_BUFFER_BYTES = 32 // uint activeParticles + 3 pads + uvec4 inspectedCell
        const val AMBIENT_TEMP_C = 22.0f

        const val BINDING_GRID_IN = 0
        const val BINDING_GRID_OUT = 1
        const val BINDING_STATS = 2

        // Phase-2 reserved binding slots
        @Suppress("unused") const val BINDING_AIR_FIELD = 3
        @Suppress("unused") const val BINDING_ELECTRIC_FIELD = 4

        private val QUAD_VERTICES = floatArrayOf(
            -1f, -1f,
             1f, -1f,
            -1f,  1f,
             1f,  1f
        )
    }

    var gridWidth: Int = 960
        private set
    var gridHeight: Int = 540
        private set

    val gridSsbo = IntArray(2)
    var statsSsbo: Int = 0
        private set
    var displayTex: Int = 0
        private set
    var quadVao: Int = 0
        private set
    private var quadVbo: Int = 0

    var activeIndex: Int = 0
        private set

    private var ambientTemplate: ByteBuffer? = null
    private val zeroStatsBuffer: ByteBuffer = ByteBuffer.allocateDirect(STATS_BUFFER_BYTES)
        .order(ByteOrder.nativeOrder())

    fun activeSsbo(): Int = gridSsbo[activeIndex]
    fun inactiveSsbo(): Int = gridSsbo[1 - activeIndex]
    fun swapBuffers() {
        activeIndex = 1 - activeIndex
    }

    fun initQuad() {
        val vaoArr = IntArray(1)
        GLES31.glGenVertexArrays(1, vaoArr, 0)
        quadVao = vaoArr[0]

        val vboArr = IntArray(1)
        GLES31.glGenBuffers(1, vboArr, 0)
        quadVbo = vboArr[0]

        val fb: FloatBuffer = ByteBuffer.allocateDirect(QUAD_VERTICES.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(QUAD_VERTICES)
        fb.position(0)

        GLES31.glBindVertexArray(quadVao)
        GLES31.glBindBuffer(GLES31.GL_ARRAY_BUFFER, quadVbo)
        GLES31.glBufferData(
            GLES31.GL_ARRAY_BUFFER,
            QUAD_VERTICES.size * 4,
            fb,
            GLES31.GL_STATIC_DRAW
        )
        GLES31.glEnableVertexAttribArray(0)
        GLES31.glVertexAttribPointer(0, 2, GLES31.GL_FLOAT, false, 0, 0)
        GLES31.glBindVertexArray(0)
        GLES31.glBindBuffer(GLES31.GL_ARRAY_BUFFER, 0)
    }

    fun allocateGrid(width: Int, height: Int) {
        releaseGrid()
        gridWidth = width
        gridHeight = height
        activeIndex = 0

        val cellCount = width * height
        val byteSize = cellCount * BYTES_PER_CELL

        // Pre-fill ambient empty grid buffer (temperature = 22.0°C)
        val initBuf = ByteBuffer.allocateDirect(byteSize).order(ByteOrder.nativeOrder())
        val intBuf = initBuf.asIntBuffer()
        val ambientBits = java.lang.Float.floatToRawIntBits(AMBIENT_TEMP_C)
        for (i in 0 until cellCount) {
            intBuf.put(0)           // cell.x = EMPTY
            intBuf.put(ambientBits) // cell.y = 22.0°C
            intBuf.put(0)           // cell.z = life 0
            intBuf.put(0)           // cell.w = flags/tint 0
        }
        initBuf.position(0)
        ambientTemplate = initBuf

        GLES31.glGenBuffers(2, gridSsbo, 0)
        for (i in 0..1) {
            initBuf.position(0)
            GLES31.glBindBuffer(GLES31.GL_SHADER_STORAGE_BUFFER, gridSsbo[i])
            GLES31.glBufferData(
                GLES31.GL_SHADER_STORAGE_BUFFER,
                byteSize,
                initBuf,
                GLES31.GL_DYNAMIC_DRAW
            )
        }

        // Stats SSBO (32 bytes)
        val statsArr = IntArray(1)
        GLES31.glGenBuffers(1, statsArr, 0)
        statsSsbo = statsArr[0]
        zeroStatsBuffer.position(0)
        GLES31.glBindBuffer(GLES31.GL_SHADER_STORAGE_BUFFER, statsSsbo)
        GLES31.glBufferData(
            GLES31.GL_SHADER_STORAGE_BUFFER,
            STATS_BUFFER_BYTES,
            zeroStatsBuffer,
            GLES31.GL_DYNAMIC_READ
        )
        GLES31.glBindBuffer(GLES31.GL_SHADER_STORAGE_BUFFER, 0)

        // Immutable RGBA8 texture for compute-shader write -> fragment-shader sample
        val texArr = IntArray(1)
        GLES31.glGenTextures(1, texArr, 0)
        displayTex = texArr[0]
        GLES31.glBindTexture(GLES31.GL_TEXTURE_2D, displayTex)
        GLES31.glTexStorage2D(GLES31.GL_TEXTURE_2D, 1, GLES31.GL_RGBA8, width, height)
        GLES31.glTexParameteri(GLES31.GL_TEXTURE_2D, GLES31.GL_TEXTURE_MIN_FILTER, GLES31.GL_NEAREST)
        GLES31.glTexParameteri(GLES31.GL_TEXTURE_2D, GLES31.GL_TEXTURE_MAG_FILTER, GLES31.GL_NEAREST)
        GLES31.glTexParameteri(GLES31.GL_TEXTURE_2D, GLES31.GL_TEXTURE_WRAP_S, GLES31.GL_CLAMP_TO_EDGE)
        GLES31.glTexParameteri(GLES31.GL_TEXTURE_2D, GLES31.GL_TEXTURE_WRAP_T, GLES31.GL_CLAMP_TO_EDGE)
        GLES31.glBindTexture(GLES31.GL_TEXTURE_2D, 0)
    }

    fun clearGrid() {
        val initBuf = ambientTemplate ?: return
        val byteSize = gridWidth * gridHeight * BYTES_PER_CELL
        for (i in 0..1) {
            initBuf.position(0)
            GLES31.glBindBuffer(GLES31.GL_SHADER_STORAGE_BUFFER, gridSsbo[i])
            GLES31.glBufferSubData(GLES31.GL_SHADER_STORAGE_BUFFER, 0, byteSize, initBuf)
        }
        resetActiveParticleCounter()
        GLES31.glBindBuffer(GLES31.GL_SHADER_STORAGE_BUFFER, 0)
        GLES31.glMemoryBarrier(GLES31.GL_BUFFER_UPDATE_BARRIER_BIT or GLES31.GL_SHADER_STORAGE_BARRIER_BIT)
    }

    fun resetActiveParticleCounter() {
        zeroStatsBuffer.position(0)
        zeroStatsBuffer.limit(4)
        GLES31.glBindBuffer(GLES31.GL_SHADER_STORAGE_BUFFER, statsSsbo)
        GLES31.glBufferSubData(GLES31.GL_SHADER_STORAGE_BUFFER, 0, 4, zeroStatsBuffer)
        zeroStatsBuffer.limit(STATS_BUFFER_BYTES)
    }

    fun releaseGrid() {
        if (gridSsbo[0] != 0 || gridSsbo[1] != 0) {
            GLES31.glDeleteBuffers(2, gridSsbo, 0)
            gridSsbo[0] = 0
            gridSsbo[1] = 0
        }
        if (statsSsbo != 0) {
            GLES31.glDeleteBuffers(1, intArrayOf(statsSsbo), 0)
            statsSsbo = 0
        }
        if (displayTex != 0) {
            GLES31.glDeleteTextures(1, intArrayOf(displayTex), 0)
            displayTex = 0
        }
        ambientTemplate = null
    }

    fun releaseAll() {
        releaseGrid()
        if (quadVao != 0) {
            GLES31.glDeleteVertexArrays(1, intArrayOf(quadVao), 0)
            quadVao = 0
        }
        if (quadVbo != 0) {
            GLES31.glDeleteBuffers(1, intArrayOf(quadVbo), 0)
            quadVbo = 0
        }
    }

    /** Phase-2 hook: reads raw packed uvec4 SSBO snapshot for offline save files. */
    @Suppress("unused")
    fun captureSnapshot(): ByteArray? {
        val byteSize = gridWidth * gridHeight * BYTES_PER_CELL
        GLES31.glBindBuffer(GLES31.GL_SHADER_STORAGE_BUFFER, activeSsbo())
        val mapped = GLES31.glMapBufferRange(
            GLES31.GL_SHADER_STORAGE_BUFFER,
            0,
            byteSize,
            GLES31.GL_MAP_READ_BIT
        ) as? ByteBuffer ?: run {
            GLES31.glBindBuffer(GLES31.GL_SHADER_STORAGE_BUFFER, 0)
            return null
        }
        val out = ByteArray(byteSize)
        mapped.get(out)
        GLES31.glUnmapBuffer(GLES31.GL_SHADER_STORAGE_BUFFER)
        GLES31.glBindBuffer(GLES31.GL_SHADER_STORAGE_BUFFER, 0)
        return out
    }

    /** Phase-2 hook: uploads raw packed uvec4 snapshot into active SSBO. */
    @Suppress("unused")
    fun restoreSnapshot(data: ByteArray) {
        val expected = gridWidth * gridHeight * BYTES_PER_CELL
        if (data.size != expected) return
        val buf = ByteBuffer.allocateDirect(expected).order(ByteOrder.nativeOrder())
        buf.put(data).position(0)
        GLES31.glBindBuffer(GLES31.GL_SHADER_STORAGE_BUFFER, activeSsbo())
        GLES31.glBufferSubData(GLES31.GL_SHADER_STORAGE_BUFFER, 0, expected, buf)
        GLES31.glBindBuffer(GLES31.GL_SHADER_STORAGE_BUFFER, 0)
        GLES31.glMemoryBarrier(GLES31.GL_BUFFER_UPDATE_BARRIER_BIT or GLES31.GL_SHADER_STORAGE_BARRIER_BIT)
    }
}

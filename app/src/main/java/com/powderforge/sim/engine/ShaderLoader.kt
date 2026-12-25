package com.powderforge.sim.engine

import android.content.res.AssetManager
import android.opengl.GLES31
import android.util.Log

/**
 * Loads GLSL ES 3.10 shaders from assets/shaders/, expands `// @include <file>` directives,
 * compiles and links compute or graphics programs with detailed info-log error reporting.
 */
object ShaderLoader {
    private const val TAG = "ShaderLoader"
    private const val SHADER_DIR = "shaders"
    private val INCLUDE_REGEX = Regex("""//\s*@include\s+(\S+)""")

    fun loadComputeProgram(assets: AssetManager, shaderFileName: String): Int {
        val source = loadWithIncludes(assets, shaderFileName)
        val shader = compileShader(GLES31.GL_COMPUTE_SHADER, source, shaderFileName)
        val program = GLES31.glCreateProgram()
        GLES31.glAttachShader(program, shader)
        GLES31.glLinkProgram(program)
        val status = IntArray(1)
        GLES31.glGetProgramiv(program, GLES31.GL_LINK_STATUS, status, 0)
        if (status[0] == GLES31.GL_FALSE) {
            val log = GLES31.glGetProgramInfoLog(program)
            GLES31.glDeleteShader(shader)
            GLES31.glDeleteProgram(program)
            throw IllegalStateException("Compute program link failed ($shaderFileName): $log")
        }
        GLES31.glDeleteShader(shader)
        return program
    }

    fun loadGraphicsProgram(
        assets: AssetManager,
        vertexFileName: String,
        fragmentFileName: String
    ): Int {
        val vertSource = loadWithIncludes(assets, vertexFileName)
        val fragSource = loadWithIncludes(assets, fragmentFileName)
        val vertShader = compileShader(GLES31.GL_VERTEX_SHADER, vertSource, vertexFileName)
        val fragShader = compileShader(GLES31.GL_FRAGMENT_SHADER, fragSource, fragmentFileName)
        val program = GLES31.glCreateProgram()
        GLES31.glAttachShader(program, vertShader)
        GLES31.glAttachShader(program, fragShader)
        GLES31.glLinkProgram(program)
        val status = IntArray(1)
        GLES31.glGetProgramiv(program, GLES31.GL_LINK_STATUS, status, 0)
        if (status[0] == GLES31.GL_FALSE) {
            val log = GLES31.glGetProgramInfoLog(program)
            GLES31.glDeleteShader(vertShader)
            GLES31.glDeleteShader(fragShader)
            GLES31.glDeleteProgram(program)
            throw IllegalStateException(
                "Graphics program link failed ($vertexFileName / $fragmentFileName): $log"
            )
        }
        GLES31.glDeleteShader(vertShader)
        GLES31.glDeleteShader(fragShader)
        return program
    }

    private fun loadWithIncludes(assets: AssetManager, fileName: String): String {
        val raw = readAssetText(assets, "$SHADER_DIR/$fileName")
        return INCLUDE_REGEX.replace(raw) { match ->
            val includeName = match.groupValues[1].trim()
            readAssetText(assets, "$SHADER_DIR/$includeName")
        }
    }

    private fun readAssetText(assets: AssetManager, path: String): String {
        return assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    private fun compileShader(type: Int, source: String, name: String): Int {
        val shader = GLES31.glCreateShader(type)
        GLES31.glShaderSource(shader, source)
        GLES31.glCompileShader(shader)
        val status = IntArray(1)
        GLES31.glGetShaderiv(shader, GLES31.GL_COMPILE_STATUS, status, 0)
        if (status[0] == GLES31.GL_FALSE) {
            val log = GLES31.glGetShaderInfoLog(shader)
            Log.e(TAG, "Shader compile failed [$name]:\n$log")
            GLES31.glDeleteShader(shader)
            throw IllegalStateException("Shader compile failed ($name): $log")
        }
        return shader
    }
}

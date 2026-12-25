package com.powderforge.sim.ui

import android.content.Context
import android.opengl.GLSurfaceView
import com.powderforge.sim.engine.PowderGlRenderer
import com.powderforge.sim.engine.SimulationStateBridge

/**
 * GLSurfaceView configured for OpenGL ES 3.1/3.2 compute shaders and persistent EGL context.
 */
class PowderGlSurfaceView(
    context: Context,
    bridge: SimulationStateBridge
) : GLSurfaceView(context) {
    init {
        setEGLContextClientVersion(3)
        setEGLConfigChooser(8, 8, 8, 8, 0, 0)
        preserveEGLContextOnPause = true
        setRenderer(PowderGlRenderer(context.applicationContext, bridge))
        renderMode = RENDERMODE_CONTINUOUSLY
    }
}

package com.powderforge.sim

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.powderforge.sim.engine.SimulationStateBridge
import com.powderforge.sim.model.SimulationSettings
import com.powderforge.sim.model.SimulationStats
import com.powderforge.sim.ui.PowderGlSurfaceView
import com.powderforge.sim.ui.PowderHud
import com.powderforge.sim.ui.SettingsSheet
import com.powderforge.sim.ui.powderCanvasGestures
import com.powderforge.sim.ui.theme.PowderForgeTheme

class MainActivity : ComponentActivity() {
    private val bridge = SimulationStateBridge(SimulationSettings())
    private var glSurfaceView: PowderGlSurfaceView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        setContent {
            PowderForgeTheme {
                var settings by remember { mutableStateOf(bridge.settings.get()) }
                var stats by remember { mutableStateOf(SimulationStats()) }
                var hudExpanded by remember { mutableStateOf(true) }
                var showSettings by remember { mutableStateOf(false) }
                var isCameraTransformed by remember { mutableStateOf(false) }

                DisposableEffect(bridge) {
                    bridge.onStatsUpdated = { latest ->
                        runOnUiThread {
                            stats = latest
                        }
                    }
                    onDispose {
                        bridge.onStatsUpdated = null
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    AndroidView(
                        modifier = Modifier
                            .fillMaxSize()
                            .powderCanvasGestures(
                                bridge = bridge,
                                onCameraTransformedChanged = { transformed ->
                                    isCameraTransformed = transformed
                                }
                            ),
                        factory = { ctx ->
                            PowderGlSurfaceView(ctx, bridge).also {
                                glSurfaceView = it
                            }
                        }
                    )

                    PowderHud(
                        settings = settings,
                        stats = stats,
                        isCameraTransformed = isCameraTransformed,
                        hudExpanded = hudExpanded,
                        onToggleHud = { hudExpanded = !hudExpanded },
                        onSettingsChange = { updated ->
                            settings = updated
                            bridge.settings.set(updated)
                        },
                        onSingleStep = { bridge.requestSingleStep() },
                        onClearCanvas = { bridge.requestClear() },
                        onResetCamera = {
                            bridge.camera.reset()
                            isCameraTransformed = false
                        },
                        onOpenSettings = { showSettings = true }
                    )

                    if (showSettings) {
                        SettingsSheet(
                            settings = settings,
                            onSettingsChange = { updated ->
                                settings = updated
                                bridge.settings.set(updated)
                            },
                            onDismiss = { showSettings = false }
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        glSurfaceView?.onResume()
    }

    override fun onPause() {
        glSurfaceView?.onPause()
        super.onPause()
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}

package com.powderforge.sim.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val ForgeBackground = Color(0xFF06080D)
val ForgeSurface = Color(0xD90E1420)
val ForgeSurfaceSolid = Color(0xFF101725)
val ForgeBorder = Color(0x3364748B)
val ForgeAccent = Color(0xFF38BDF8)
val ForgeWarm = Color(0xFFF59E0B)
val ForgeDanger = Color(0xFFEF4444)
val ForgeTextPrimary = Color(0xFFF1F5F9)
val ForgeTextSecondary = Color(0xFF94A3B8)

private val PowderDarkColorScheme = darkColorScheme(
    primary = ForgeAccent,
    onPrimary = Color(0xFF04131E),
    secondary = ForgeWarm,
    onSecondary = Color(0xFF1E1102),
    background = ForgeBackground,
    onBackground = ForgeTextPrimary,
    surface = ForgeSurfaceSolid,
    onSurface = ForgeTextPrimary,
    surfaceVariant = Color(0xFF182235),
    onSurfaceVariant = ForgeTextSecondary,
    error = ForgeDanger,
    outline = Color(0xFF334155)
)

@Composable
fun PowderForgeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PowderDarkColorScheme,
        content = content
    )
}

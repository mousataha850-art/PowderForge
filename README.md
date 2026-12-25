# PowderForge

**Phase 1 — Rock-Solid v1 Foundation**

A 100% offline, ad-free, native Android GPU-accelerated falling-sand / powder physics simulator inspired by *The Powder Toy*, built with **OpenGL ES 3.1 Compute Shaders (`#version 310 es`)**, **SSBOs**, **Kotlin**, and **Jetpack Compose (Material 3)**.

## Highlights
- **Zero-Race-Condition GPU Physics:** Margolus `2×2` neighborhood cellular automaton (`sim_physics.comp`) cycling all four block offsets `(0,0), (1,0), (0,1), (1,1)` with strict mass conservation and deterministic PCG hashing.
- **Modular Compute Shader Pipeline (`app/src/main/assets/shaders/`):**
  - `brush_input.comp` — Capsule/line-segment stroke interpolation (Circle, Square, Spray, Replace/Empty-Only, Erase, Heat, Cool).
  - `sim_physics.comp` — Gravity, density swapping, piling, liquid dispersion, gas buoyancy, and chemical reactions.
  - `sim_heat.comp` — Ping-pong double-buffered thermal diffusion, phase changes, ignition, and workgroup-reduced particle counting.
  - `render_prepare.comp` — Packed `uvec4` SSBO to immutable `RGBA8` texture with blackbody glow, `3×3` emissive halo, and Thermal Heatmap mode (broad ES 3.1 mobile GPU compatibility).
  - `render.vert` / `render.frag` — Hardware-accelerated pan & zoom (`1×`–`12×`) with nearest-neighbor crisp pixels and brush ring preview.
- **21 Reactive Elements + 3 Tools (5 Categories):**
  - **Solids:** Wall, Stone, Wood, Metal, Ice, Glass
  - **Powders:** Sand, Gunpowder, Salt, Snow
  - **Liquids:** Water (plus Saltwater/Brine state), Oil, Lava, Acid, Liquid Nitrogen
  - **Gases:** Fire, Steam, Smoke, Methane
  - **Tools:** Eraser, Clone, Void, Heat Tool, Cool Tool
- **Scalable Grid Resolution:** `640×360`, `960×540` (default), `1280×720`.
- **100% Offline:** Zero `INTERNET` or network permissions.

## Download APK
Download the prebuilt debug APK from the [Releases](https://github.com/mousataha850-art/PowderForge/releases) page and install it on any Android 8.0+ (API 26+) device supporting OpenGL ES 3.1.

## Build from Source
Requirements: JDK 17/21 and Android SDK 35.

```bash
./gradlew testDebugUnitTest assembleDebug
```

Output APK: `app/build/outputs/apk/debug/app-debug.apk`

## Phase 2 Hooks Ready
- Reserved SSBO binding slots in `GpuSimulationBuffers.kt`: `BINDING_AIR_FIELD = 3` (pressure/velocity) and `BINDING_ELECTRIC_FIELD = 4` (electricity/sparks).
- Reserved bits in packed `uvec4` cell layout (`cell.x [16..31]`, `cell.w [22..31]`, and `elementId` `22..255`).
- Snapshot helpers `captureSnapshot()` and `restoreSnapshot(ByteArray)` ready for offline save/load.

## Credits
Element physics constants, density ordering, and reaction behaviors were studied from the open-source [The Powder Toy](https://github.com/The-Powder-Toy/The-Powder-Toy) (GPLv3).

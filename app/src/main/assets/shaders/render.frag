#version 310 es
precision highp float;

in vec2 vScreenUv;
out vec4 fragColor;

uniform sampler2D uGridTex;
uniform vec2 uCameraCenter;     // Normalized [0,1] grid center
uniform vec2 uFitScale;         // Aspect-fit scale mapping view -> grid UV
uniform float uZoom;
uniform vec2 uGridSize;
uniform vec2 uBrushPos;         // Grid cell coordinates
uniform float uBrushRadius;     // Grid cell radius
uniform int uBrushShape;        // 0=Circle, 1=Square, 2=Spray
uniform int uBrushActive;

void main() {
    vec2 gridUv = uCameraCenter + (vScreenUv - vec2(0.5)) / (uFitScale * uZoom);

    // Subtle dark matte outside the simulation bounds with thin slate frame
    if (gridUv.x < 0.0 || gridUv.x > 1.0 || gridUv.y < 0.0 || gridUv.y > 1.0) {
        vec2 edgeDist = max(max(-gridUv, gridUv - vec2(1.0)), vec2(0.0));
        float pxBorder = max(edgeDist.x * uGridSize.x, edgeDist.y * uGridSize.y);
        if (pxBorder < 1.5) {
            fragColor = vec4(0.14, 0.19, 0.27, 1.0);
        } else {
            fragColor = vec4(0.024, 0.031, 0.047, 1.0);
        }
        return;
    }

    vec4 col = texture(uGridTex, gridUv);

    // Faint brush preview ring on active touch
    if (uBrushActive != 0) {
        vec2 gPos = gridUv * uGridSize;
        vec2 delta = gPos - uBrushPos;
        float ringDist;
        if (uBrushShape == 1) {
            ringDist = abs(max(abs(delta.x), abs(delta.y)) - uBrushRadius);
        } else {
            ringDist = abs(length(delta) - uBrushRadius);
        }
        float thickness = max(0.8 / max(uZoom, 1.0), 0.35);
        if (ringDist < thickness) {
            col.rgb = mix(col.rgb, vec3(0.92, 0.96, 1.0), 0.42);
        }
    }

    fragColor = col;
}

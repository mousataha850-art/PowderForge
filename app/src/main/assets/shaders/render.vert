#version 310 es
precision highp float;

layout(location = 0) in vec2 aPos;
out vec2 vScreenUv;

void main() {
    gl_Position = vec4(aPos, 0.0, 1.0);
    // Map NDC [-1, 1] to top-left origin screen UV [0, 1] (y=0 top, y=1 bottom)
    vScreenUv = vec2(aPos.x * 0.5 + 0.5, 0.5 - aPos.y * 0.5);
}

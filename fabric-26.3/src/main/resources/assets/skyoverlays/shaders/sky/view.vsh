#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) out vec3 viewDir;

// A cube around the camera, built from the vertex index so no vertex buffer is needed.
void main() {
    int corner = gl_VertexIndex % 6;
    int face = gl_VertexIndex / 6;
    vec2 uv = vec2(corner == 1 || corner == 2 || corner == 4, corner == 2 || corner == 4 || corner == 5) * 2.0 - 1.0;
    float side = float(face % 2) * 2.0 - 1.0;
    int axis = face / 2;
    vec3 p = axis == 0 ? vec3(side, uv) : axis == 1 ? vec3(uv.x, side, uv.y) : vec3(uv, side);

    viewDir = p;
    gl_Position = ProjMat * ModelViewMat * vec4(p * 100.0, 1.0);
    // Depth is unused; a fixed value keeps the cube clear of the near and far planes.
    gl_Position.z = 0.5 * gl_Position.w;
}

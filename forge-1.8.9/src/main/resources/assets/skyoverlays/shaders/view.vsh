#version 120

varying vec3 viewDir;

// A cube around the camera. Only the rotation is used, so third person does not move the sky.
void main() {
    viewDir = gl_Vertex.xyz;
    gl_Position = gl_ProjectionMatrix * vec4(mat3(gl_ModelViewMatrix) * gl_Vertex.xyz * 100.0, 1.0);
    // Depth is unused; a fixed value keeps the cube clear of the near and far planes.
    gl_Position.z = 0.5 * gl_Position.w;
}

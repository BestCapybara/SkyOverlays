#version 120

uniform vec4 Shift; // for the outline: sideways in clip space, and how far back in blocks
uniform vec4 Paint; // texture detail, pattern size, 1 = fixed to the screen, 1 = glow

varying vec2 texCoord;
varying vec3 light;

uniform sampler2D Lightmap;

void main() {
    vec4 eye = gl_ModelViewMatrix * gl_Vertex;
    // Straight away from the camera, so the shape on the screen stays the same.
    eye.xyz *= 1.0 + Shift.z / max(length(eye.xyz), 0.1);
    gl_Position = gl_ProjectionMatrix * eye;
    gl_Position.xy += Shift.xy * gl_Position.w;
    texCoord = (gl_TextureMatrix[0] * gl_MultiTexCoord0).st;
    vec3 normal = normalize(gl_NormalMatrix * gl_Normal);
    float facing = max(dot(normal, normalize(gl_LightSource[0].position.xyz)), 0.0) + max(dot(normal, normalize(gl_LightSource[1].position.xyz)), 0.0);
    float shade = min(0.4 + 0.6 * facing, 1.0);
    vec3 around = texture2DLod(Lightmap, (gl_TextureMatrix[1] * gl_MultiTexCoord1).st, 0.0).rgb;
    light = mix(shade * around, vec3(mix(shade, 1.0, 0.6)), Paint.w);
}

// Shared by both mods. Stays inside GLSL 1.20: no unsigned ints, no integer %, no bit operations.
// Needs vec3 hash3(ivec3) from the mod's own hash.glsl.

float corner(ivec3 cell, vec3 f, ivec3 o) {
    return dot(hash3(cell + o) * 2.0 - 1.0, f - vec3(o));
}

// Gradient noise, roughly -0.8 to 0.8.
float noise(vec3 p) {
    ivec3 i = ivec3(floor(p));
    vec3 f = fract(p);
    vec3 u = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
    return mix(
        mix(mix(corner(i, f, ivec3(0, 0, 0)), corner(i, f, ivec3(1, 0, 0)), u.x),
            mix(corner(i, f, ivec3(0, 1, 0)), corner(i, f, ivec3(1, 1, 0)), u.x), u.y),
        mix(mix(corner(i, f, ivec3(0, 0, 1)), corner(i, f, ivec3(1, 0, 1)), u.x),
            mix(corner(i, f, ivec3(0, 1, 1)), corner(i, f, ivec3(1, 1, 1)), u.x), u.y), u.z);
}

float fbm(vec3 p, int octaves) {
    float sum = 0.0;
    float gain = 0.5;
    for (int i = 0; i < octaves; i++) {
        sum += gain * noise(p);
        p = p * 2.03 + vec3(17.3, 5.1, 9.7);
        gain *= 0.5;
    }
    return sum;
}

mat2 spin(float a) {
    float s = sin(a), c = cos(a);
    return mat2(c, -s, s, c);
}

// The image plane around a direction: xy across it, z towards it.
vec3 facing(vec3 d, vec3 center) {
    vec3 u = normalize(cross(vec3(0.0, 1.0, 0.0), center));
    return vec3(dot(d, u), dot(d, cross(center, u)), dot(d, center));
}

// Soft drifting dots. Each lives in a cell of a 3D grid that slides past the sky sphere and fades as it crosses.
float particles(vec3 d, float cells, vec3 move, float radius, float seed) {
    vec3 p = d * cells + move;
    vec3 cell = floor(p);
    vec3 h = hash3(ivec3(cell) + ivec3(int(seed) * 57));
    vec3 spot = 0.5 + (h - 0.5) * max(1.0 - radius * 2.0, 0.0);
    float size = radius * (0.45 + 0.55 * h.x);
    float dist = length(fract(p) - spot) / size;
    return smoothstep(1.0, 0.0, dist) * (0.4 + 0.6 * h.y);
}

// Shared by both mods, so keep to GLSL 1.20 (see noise.glsl).
// Needs the settings (Timing, Look, Color...) and noise.glsl. Drawn at full resolution.

// One jittered star per cell of a grid on each cube face. Stars stay inside their cell, so none are cut off.
vec3 starLayer(vec3 d, float cells, float pixel, float chance, float seed) {
    vec3 a = abs(d);
    float face;
    vec2 uv;
    float major;
    if (a.x >= a.y && a.x >= a.z) { major = a.x; uv = d.yz / a.x; face = d.x > 0.0 ? 0.0 : 1.0; }
    else if (a.y >= a.z) { major = a.y; uv = d.xz / a.y; face = d.y > 0.0 ? 2.0 : 3.0; }
    else { major = a.z; uv = d.xy / a.z; face = d.z > 0.0 ? 4.0 : 5.0; }

    // Equal-angle spacing, so stars do not crowd together at the cube corners.
    vec2 grid = atan(uv) * 1.2732395 * cells;
    ivec3 id = ivec3(floor(grid), int(face + seed * 8.0));
    vec3 h = hash3(id);
    if (h.z > chance) return vec3(0.0);
    vec3 h2 = hash3(id + ivec3(0, 0, 977));
    vec2 star = tan((floor(grid) + 0.5 + (h.xy - 0.5) * 0.7) / cells * 0.7853982);
    float dist = distance(vec3(uv, 1.0) * major, normalize(vec3(star, 1.0)));
    float magnitude = h2.x * h2.x * h2.x;
    float radius = pixel * mix(0.75, 1.5, magnitude);
    float twinkle = 0.75 + 0.25 * sin(Timing.y * mix(0.8, 3.0, h2.y) + h2.z * 6.2832);
    float light = exp(-dist * dist / (radius * radius)) * mix(0.3, 1.2, magnitude) * twinkle;
    return mix(vec3(1.0), mix(ColorLight.rgb, ColorAccent.rgb, h2.y), 0.35) * light;
}

vec3 meteor(vec3 d, float slot, float pixel) {
    float period = 3.1 + slot * 1.27;
    float clock = Timing.x / period + slot * 0.37;
    vec3 h = hash3(ivec3(int(floor(clock)), int(slot), 71));
    vec3 h2 = hash3(ivec3(int(floor(clock)), int(slot), 193));
    float life = fract(clock) * period / mix(0.8, 1.5, h.z);
    if (life > 1.0) return vec3(0.0);

    float yaw = h.x * 6.2832;
    float height = mix(0.35, 0.9, h.y);
    vec3 from = vec3(cos(yaw) * sqrt(1.0 - height * height), height, sin(yaw) * sqrt(1.0 - height * height));
    vec3 side = normalize(cross(from, vec3(0.0, 1.0, 0.0)));
    vec3 along = normalize(cross(side, from) * -0.75 + side * (h2.x - 0.5) * 1.6);
    vec3 normal = cross(from, along);

    float across = asin(clamp(dot(d, normal), -1.0, 1.0));
    float back = life * mix(0.45, 0.8, h2.y) - atan(dot(d, along), dot(d, from));
    float len = mix(0.14, 0.3, h2.z);
    float fade = sin(life * 3.14159);
    float width = max(pixel * 0.9, 0.0011);
    float tail = back > 0.0 && back < len ? pow(1.0 - back / len, 2.2) : 0.0;
    float head = exp(-(back * back + across * across) / (width * width * 3.5));
    float core = exp(-across * across / (width * width));
    return (mix(ColorAccent.rgb, vec3(1.0), 0.5) * (head * 1.3 + tail * core)) * fade * 1.4;
}

// Turns the soft layer into the finished picture: stars, meteors, brightness, horizon and dither.
vec3 finish(vec3 d, vec4 base, float pixel) {
    vec3 color = base.rgb;

    if (Look.y > 0.001 && base.a > 0.01) {
        // Stars are sized in pixels, so small previews need fewer of them.
        float density = clamp(Target.w / 600.0, 0.12, 1.0);
        vec3 stars = starLayer(d, 14.0, pixel * 1.3, 0.4 * density, 0.0) + starLayer(d, 38.0, pixel, 0.3 * density, 1.0) * 0.7;
        color += stars * base.a * Look.y;
    }
    if (Look.z > 0.001) {
        for (int i = 0; i < 6; i++) {
            color += meteor(d, float(i), pixel) * Look.z;
        }
    }

    color *= Look.x;
    // Soft shoulder, so bright spots keep their hue instead of clipping.
    vec3 over = max(color - 0.8, 0.0);
    color = min(color, 0.8) + 0.2 * (1.0 - exp(-over * 5.0));
    // Fade to the fog color at the horizon, where fogged terrain meets the sky.
    color = mix(color, Haze.rgb, Haze.a * exp(-d.y * d.y * 90.0));
    // Slow gradients band badly in 8 bits without a little dither.
    vec3 grain = hash3(ivec3(ivec2(gl_FragCoord.xy), 5)) + hash3(ivec3(ivec2(gl_FragCoord.xy), 6)) - 1.0;
    color = max(color + grain / 255.0, 0.0);
    return color;
}

// How much of a pixel is inside the rounded corners of a preview. Edge.x is the radius, in pixels.
float corners(vec2 at) {
    vec2 past = abs(at - Target.zw * 0.5) - Target.zw * 0.5 + Edge.x;
    return Edge.x > 0.0 ? clamp(Edge.x - length(max(past, 0.0)) + 0.5, 0.0, 1.0) : 1.0;
}

// Shared by both mods, so keep to GLSL 1.20 (see noise.glsl).
// Needs the settings (Timing, Look, Color...) and noise.glsl.

// Every style is a function of a 3D direction, so there are no seams or poles.
// Returns the color, and in alpha how much of the stars shows through.

vec3 ramp(float x) {
    x = clamp(x, 0.0, 1.0);
    vec3 low = mix(ColorDeep.rgb, ColorMid.rgb, smoothstep(0.0, 0.5, x));
    return mix(low, ColorLight.rgb, smoothstep(0.45, 1.0, x));
}

// Broad folds of two colors that turn around a slow noise field.
// Inspired by GradientFlow by hahnzhu (https://www.shadertoy.com/view/wdyczG, CC BY-NC-SA 3.0).
vec4 flow(vec3 d, float t, float s) {
    float turn = noise(d * 0.8 * s + vec3(0.0, t * 0.07, 11.0));
    vec3 q = d;
    q.xz *= spin(turn * 5.5 + 0.6);
    q.xy *= spin(turn * 3.0 - 0.4);
    q.x += sin(q.y * 5.0 * s + t * 0.9) / 16.0;
    q.y += sin(q.x * 7.5 * s + t * 0.9) / 10.0;
    q.x += sin(q.z * 4.0 * s - t * 0.6) / 14.0;
    float x = smoothstep(-0.8, 0.95, q.x + q.y * 0.25);
    vec3 c = ramp(x);
    c = mix(c, ColorAccent.rgb, 0.35 * smoothstep(0.7, 1.0, x));
    return vec4(c, 0.0);
}

// Billowing gas with bright filaments and stars in the gaps.
vec4 nebula(vec3 d, float t, float s) {
    vec3 p = d * 1.5 * s;
    vec3 drift = vec3(t * 0.018, t * 0.011, -t * 0.014);
    vec3 warp = vec3(fbm(p + drift, 3), fbm(p + vec3(5.2, 1.3, 8.1) - drift, 3), fbm(p + vec3(9.7, 2.8, 3.4), 3));
    float cloud = fbm(p + warp * 2.6 + drift, 5) + 0.5;
    float vein = 1.0 - abs(fbm(p * 1.7 - warp * 2.2 - drift, 4)) * 3.2;
    float body = smoothstep(0.3, 0.85, cloud);
    vec3 c = ColorDeep.rgb * 0.45;
    c = mix(c, ColorMid.rgb, body);
    c = mix(c, ColorLight.rgb, body * smoothstep(0.1, 0.55, warp.x + 0.25) * 0.8);
    c += ColorAccent.rgb * pow(max(vein, 0.0), 6.0) * body * 0.5;
    return vec4(c, 1.0 - body * 0.85);
}

// Curtains of light hanging overhead.
vec4 aurora(vec3 d, float t, float s) {
    vec3 c = mix(ColorDeep.rgb * 0.55, ColorDeep.rgb * 0.2, smoothstep(-0.1, 0.8, d.y));
    float glow = 0.0;
    vec3 light = vec3(0.0);
    if (d.y > 0.02) {
        const int STEPS = 22;
        // Offset each pixel's samples so the slices blend together.
        float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
        for (int i = 0; i < STEPS; i++) {
            float h = (float(i) + jitter) / float(STEPS);
            vec2 p = d.xz * (1.0 + h * 0.75) / (d.y + 0.12) * 0.55 * s;
            float bend = noise(vec3(p * 0.7, t * 0.05)) * 1.7;
            float band = noise(vec3(p.x * 0.55 + bend, p.y * 1.5 + bend * 0.8, t * 0.035 + 4.0));
            float curtain = pow(max(1.0 - abs(band) * 6.5, 0.0), 2.0);
            float rays = 0.65 + 0.6 * noise(vec3(p * 6.0 + bend * 3.0, t * 0.25));
            float fall = smoothstep(0.0, 0.1, h) * exp(-h * 2.6);
            vec3 tint = mix(ColorLight.rgb, ColorAccent.rgb, smoothstep(0.15, 0.8, h));
            light += tint * curtain * rays * fall;
            glow += curtain * fall;
        }
        float fade = smoothstep(0.02, 0.28, d.y);
        light *= fade * 6.5 / float(STEPS);
        glow *= fade * 6.5 / float(STEPS);
    }
    c += light + ColorMid.rgb * 0.18 * exp(-abs(d.y) * 5.0);
    return vec4(c, clamp(1.0 - glow * 0.7, 0.15, 1.0));
}

// A slowly turning band of stars cut by dust lanes.
vec4 galaxy(vec3 d, float t, float s) {
    vec3 q = d;
    q.xz *= spin(t * 0.006);
    q.xy *= spin(0.95);
    float warp = fbm(q * 2.2 * s + vec3(0.0, t * 0.01, 0.0), 4);
    float b = q.y + warp * 0.22;
    float band = exp(-b * b * 11.0);
    float core = exp(-b * b * 38.0) * (0.45 + 0.55 * smoothstep(-0.4, 1.0, q.x));
    float dust = smoothstep(0.02, 0.42, fbm(q * vec3(3.2, 7.0, 3.2) * s + warp * 1.5, 5) + 0.24 + abs(b) * 0.7);
    float mist = fbm(q * 4.5 * s - vec3(t * 0.012), 4) + 0.55;
    vec3 c = ColorDeep.rgb * 0.42;
    c += ColorMid.rgb * band * mist * 0.75;
    c += ColorLight.rgb * core * mist * mix(0.25, 1.0, dust) * 0.95;
    c += ColorAccent.rgb * core * core * dust * 0.4;
    c *= mix(1.0, 0.35 + 0.65 * dust, band);
    return vec4(c, 0.65 + 0.35 * dust);
}

// A clear night for shooting stars, which are drawn at full resolution later.
vec4 meteors(vec3 d, float t, float s) {
    float up = d.y * 0.5 + 0.5;
    vec3 c = mix(ColorMid.rgb * 0.75, ColorDeep.rgb * 0.4, smoothstep(0.42, 0.85, up));
    c = mix(ColorDeep.rgb * 0.3, c, smoothstep(0.2, 0.52, up));
    float haze = fbm(d * 2.0 * s + vec3(t * 0.012, 0.0, t * 0.009), 4) + 0.45;
    c += ColorLight.rgb * haze * haze * 0.28 * exp(-abs(d.y - 0.05) * 2.6);
    return vec4(c, smoothstep(-0.15, 0.15, d.y));
}

// Fine glowing threads that ripple like cloth.
vec4 silk(vec3 d, float t, float s) {
    vec3 c = mix(ColorDeep.rgb * 0.35, ColorDeep.rgb * 0.8, d.y * 0.5 + 0.5);
    float fold = noise(d * 1.2 * s + vec3(0.0, t * 0.04, 0.0));
    float detail = noise(d * 2.3 * s + vec3(t * 0.05, 7.0, 0.0));
    float sheet = d.y * 1.4 + fold * 1.5 + detail * 0.35;
    for (int i = 0; i < 6; i++) {
        float k = float(i) / 5.0;
        float wave = sheet + (k - 0.5) * 1.5 + 0.16 * noise(d * (1.6 + k) * s + vec3(t * 0.08, k * 13.0, 0.0));
        float line = abs(wave);
        float threads = 0.7 + 0.3 * sin(wave * 95.0 + fold * 14.0);
        float glow = 0.012 / (line + 0.012) + exp(-line * 9.0) * 0.32 * threads;
        c += mix(ColorMid.rgb, mix(ColorLight.rgb, ColorAccent.rgb, k), 0.35 + 0.65 * k) * glow * 0.55;
    }
    return vec4(c, 0.25);
}

// Slow fire: cells of dark crust with hot cracks between them.
vec4 inferno(vec3 d, float t, float s) {
    vec3 p = d * 1.25 * s;
    p.y -= t * 0.05;
    float w1 = fbm(p + vec3(0.0, -t * 0.04, 3.0), 4);
    float w2 = fbm(p + vec3(6.1, t * 0.03, 1.7), 4);
    float heat = fbm(p + vec3(w1, w2, w1 - w2) * 1.7, 5);
    float crack = pow(max(1.0 - abs(heat) * 4.2, 0.0), 3.0) * smoothstep(-0.3, 0.3, w2 + 0.1);
    float glow = smoothstep(-0.35, 0.45, heat + w1 * 0.5) * (0.75 - 0.35 * d.y);
    vec3 c = mix(ColorDeep.rgb * 0.35, ColorMid.rgb, glow);
    c = mix(c, ColorLight.rgb, crack * 0.8);
    c += ColorAccent.rgb * pow(crack, 4.0) * 0.55;
    return vec4(c, 0.0);
}

// Light seen from under water.
vec4 tides(vec3 d, float t, float s) {
    vec3 p = d * 2.4 * s;
    p += vec3(noise(p * 0.6 + t * 0.06), noise(p * 0.6 + 9.0 - t * 0.05), noise(p * 0.6 + 21.0)) * 0.9;
    float a = 1.0 - abs(noise(p + vec3(0.0, t * 0.12, 0.0))) * 2.4;
    float b = 1.0 - abs(noise(p * 1.35 + vec3(31.0, -t * 0.1, t * 0.05))) * 2.4;
    float web = pow(max(a, 0.0), 5.0) * 0.55 + pow(max(b, 0.0), 5.0) * 0.45 + pow(max(a * b, 0.0), 6.0) * 0.8;
    float depth = smoothstep(-0.9, 0.95, d.y + noise(d * 1.1 + t * 0.03) * 0.4);
    vec3 c = mix(ColorDeep.rgb * 0.5, ColorMid.rgb, depth);
    c += mix(ColorLight.rgb, ColorAccent.rgb, clamp(web, 0.0, 1.0)) * web * mix(0.18, 0.75, depth);
    return vec4(c, 0.0);
}

// Soft daylight clouds.
vec4 clouds(vec3 d, float t, float s) {
    vec3 p = d * vec3(1.7, 3.4, 1.7) * s + vec3(t * 0.022, 0.0, t * 0.012);
    float n = fbm(p + fbm(p * 0.8, 3) * 0.9, 5);
    float lit = n - fbm(p + vec3(0.12, 0.42, 0.08), 4);
    float cover = smoothstep(-0.12, 0.28, n);
    vec3 c = mix(ColorLight.rgb, ColorMid.rgb, smoothstep(-0.25, 0.75, d.y));
    vec3 puff = mix(mix(ColorMid.rgb, ColorLight.rgb, 0.55), mix(ColorAccent.rgb, vec3(1.0), 0.35), clamp(0.55 + lit * 2.2, 0.0, 1.0));
    return vec4(mix(c, puff, cover), 0.0);
}

// A low sun behind streaks of cloud.
vec4 sunset(vec3 d, float t, float s) {
    vec3 sun = normalize(vec3(0.75, 0.1, 0.55));
    float near = max(dot(d, sun), 0.0);
    float up = clamp(d.y, 0.0, 1.0);
    vec3 c = mix(ColorLight.rgb, ColorMid.rgb, smoothstep(0.0, 0.3, up));
    c = mix(c, ColorDeep.rgb, smoothstep(0.2, 0.85, up));
    c = mix(c, ColorDeep.rgb * 0.8, smoothstep(0.05, -0.5, d.y));
    c *= 0.65 + 0.35 * near;
    c += ColorAccent.rgb * (pow(near, 14.0) * 0.4 + pow(near, 400.0) * 0.9);
    vec3 p = d * vec3(1.6, 8.5, 1.6) * s + vec3(t * 0.02, 0.0, t * 0.008);
    float n = fbm(p + fbm(p * 0.7, 3), 5);
    float streak = smoothstep(0.0, 0.32, n) * smoothstep(-0.05, 0.12, d.y) * smoothstep(1.0, 0.45, d.y);
    vec3 lit = mix(ColorDeep.rgb * 1.2, mix(ColorLight.rgb, ColorAccent.rgb, 0.4), clamp(pow(near, 2.5) + 0.25 - n * 0.4, 0.0, 1.0));
    return vec4(mix(c, lit, streak * 0.8), smoothstep(0.45, 0.95, d.y) * (1.0 - streak) * 0.5);
}

// Dark rolling clouds, lit from inside by lightning.
vec4 storm(vec3 d, float t, float s) {
    vec3 p = d * vec3(1.6, 2.6, 1.6) * s;
    vec3 drift = vec3(t * 0.04, 0.0, t * 0.025);
    float w = fbm(p + drift, 4);
    float n = fbm(p * 1.4 + w * 2.0 - drift * 0.5, 5);
    vec3 c = mix(ColorDeep.rgb * 0.6, ColorMid.rgb * 1.15, smoothstep(-0.4, 0.5, n + w * 0.4));
    for (int i = 0; i < 2; i++) {
        float clock = t * 0.42 + float(i) * 0.53;
        vec3 h = hash3(ivec3(int(floor(clock)), i, 401));
        float f = fract(clock);
        float flash = (exp(-f * 9.0) + 0.7 * exp(-abs(f - 0.2) * 28.0)) * step(0.2, h.z);
        vec3 center = normalize(vec3(cos(h.x * 6.2832), 0.3 + h.y * 0.4, sin(h.x * 6.2832)));
        vec3 q = facing(d, center);
        c += ColorLight.rgb * flash * exp(-dot(d - center, d - center) * 4.5) * (0.5 + n * 1.2 + 0.35);
        if (q.z > 0.0 && abs(q.y) < 0.45) {
            float path = noise(vec3(q.y * 6.0, h.xy * 40.0)) * 0.22 + noise(vec3(q.y * 24.0, h.yz * 40.0)) * 0.05;
            float bolt = 0.0035 / (abs(q.x - path) + 0.0035) * smoothstep(0.45, 0.2, abs(q.y));
            c += ColorAccent.rgb * bolt * flash * 1.6;
        }
    }
    return vec4(c, 0.0);
}

// Slow interfering waves.
vec4 plasma(vec3 d, float t, float s) {
    vec3 p = d * 2.6 * s;
    float v = sin(p.x * 1.7 + t * 0.31) + sin(p.y * 2.1 - t * 0.27) + sin(p.z * 1.9 + t * 0.23);
    v += sin(length(p + vec3(sin(t * 0.13), cos(t * 0.17), sin(t * 0.11)) * 1.6) * 3.0 - t * 0.4);
    v += sin((p.x + p.y + p.z) * 1.1 + t * 0.2 + v * 0.6);
    float x = 0.5 + 0.5 * sin(v * 1.25);
    return vec4(mix(ramp(x), ColorAccent.rgb, 0.5 * pow(x, 6.0)), 0.0);
}

// Facets of slowly breathing glass.
vec4 crystal(vec3 d, float t, float s) {
    vec3 p = d * 2.7 * s;
    vec3 cell = floor(p);
    vec3 f = fract(p);
    float f1 = 9.0;
    float f2 = 9.0;
    vec3 id = vec3(0.0);
    for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
        vec3 o = vec3(float(x), float(y), float(z));
        vec3 h = hash3(ivec3(cell + o));
        vec3 r = o + 0.5 + 0.38 * sin(h * 6.2832 + t * (0.12 + 0.16 * h.yzx)) - f;
        float dist = dot(r, r);
        if (dist < f1) { f2 = f1; f1 = dist; id = h; }
        else if (dist < f2) { f2 = dist; }
    }
    float edge = sqrt(f2) - sqrt(f1);
    float shine = 0.5 + 0.5 * sin(id.x * 20.0 + t * 0.35 + dot(d, id - 0.5) * 9.0);
    vec3 c = ramp(id.y * 0.6 + shine * 0.4) * (0.4 + 0.5 * shine);
    c += ColorLight.rgb * exp(-edge * 26.0) * 0.55 + ColorAccent.rgb * exp(-edge * 90.0) * 0.6;
    return vec4(c, 0.0);
}

// Sparks rising out of a glow below.
vec4 embers(vec3 d, float t, float s) {
    float smoke = fbm(d * vec3(1.8, 1.3, 1.8) * s - vec3(0.0, t * 0.06, 0.0), 5) + 0.4;
    vec3 c = mix(ColorMid.rgb * 0.75, ColorDeep.rgb * 0.3, smoothstep(-0.45, 0.65, d.y));
    c = mix(c, ColorDeep.rgb * 0.25 + ColorMid.rgb * 0.35 * smoke, 0.55);
    c += ColorLight.rgb * exp(-max(d.y + 0.15, 0.0) * 5.0) * 0.28 * smoke;
    for (int i = 0; i < 5; i++) {
        float k = float(i);
        vec3 sway = vec3(sin(t * 0.3 + k * 2.0 + d.y * 3.0), 0.0, cos(t * 0.25 + k + d.y * 2.0)) * 0.5;
        float spark = particles(d, 8.0 + k * 5.0, sway - vec3(0.0, t * (0.5 + 0.22 * k), 0.0) + k * 11.0, 0.16, k);
        c += mix(ColorLight.rgb, ColorAccent.rgb, spark) * spark * spark * 2.4 * smoothstep(1.1, -0.2, d.y);
    }
    return vec4(c, 0.0);
}

// Mirrored patterns that never stop folding.
vec4 kaleidoscope(vec3 d, float t, float s) {
    vec3 p = d * 1.25 * s;
    float trap = 9.0;
    float lines = 9.0;
    for (int i = 0; i < 6; i++) {
        p = abs(p) - vec3(0.42, 0.36, 0.3);
        p.xy *= spin(0.55 + t * 0.021);
        p.yz *= spin(0.8 - t * 0.016);
        p *= 1.22;
        trap = min(trap, length(p.xz));
        lines = min(lines, abs(p.y));
    }
    float x = 0.5 + 0.5 * sin(length(p) * 2.4 - t * 0.25);
    vec3 c = ramp(x * 0.8) * 0.75;
    c += ColorLight.rgb * exp(-trap * 7.0) * 0.6 + ColorAccent.rgb * exp(-lines * 34.0) * 0.55;
    return vec4(c, 0.0);
}

// A moving height map drawn as contour lines.
vec4 contours(vec3 d, float t, float s) {
    float h = fbm(d * 1.35 * s + vec3(t * 0.014, t * 0.02, 0.0), 3) * 13.0;
    float w = max(fwidth(h), 0.0001);
    float line = 1.0 - smoothstep(w * 0.7, w * 1.9, abs(fract(h) - 0.5));
    float bold = 1.0 - smoothstep(w * 1.2, w * 2.8, abs(fract(h / 5.0) - 0.5) * 5.0);
    vec3 c = mix(ColorDeep.rgb * 0.55, ColorMid.rgb * 0.75, clamp(floor(h + 0.5) / 12.0 + 0.45, 0.0, 1.0));
    c = mix(c, ColorLight.rgb, line * 0.55);
    return vec4(mix(c, ColorAccent.rgb, bold * 0.85), 0.0);
}

// Ink folding through water.
vec4 marble(vec3 d, float t, float s) {
    vec3 p = d * 1.1 * s;
    for (int i = 0; i < 4; i++) {
        float k = float(i);
        p += vec3(noise(p.yzx * 1.4 + k * 5.0 + t * 0.025), noise(p.zxy * 1.4 + k * 9.0 - t * 0.02), noise(p * 1.4 + k * 3.0)) * 0.85;
    }
    float v = noise(p * 1.3);
    float bands = 0.5 + 0.5 * sin(v * 17.0 + p.y * 2.5);
    vec3 c = mix(ColorDeep.rgb * 0.8, ColorMid.rgb, smoothstep(0.05, 0.6, bands));
    c = mix(c, ColorLight.rgb, smoothstep(0.55, 0.95, bands) * 0.85);
    return vec4(mix(c, ColorAccent.rgb, pow(bands, 14.0) * 0.8), 0.0);
}

// The moon in front of the sun.
vec4 eclipse(vec3 d, float t, float s) {
    vec3 q = facing(d, normalize(vec3(0.5, 0.55, -0.67)));
    float mist = fbm(d * vec3(1.6, 3.2, 1.6) * s + vec3(t * 0.015, 0.0, 0.0), 5) + 0.45;
    vec3 c = mix(ColorMid.rgb * 0.6, ColorDeep.rgb * 0.35, smoothstep(-0.15, 0.7, d.y));
    c *= 0.55 + 0.75 * mist;
    float stars = 0.8;
    if (q.z > 0.0) {
        float r = length(q.xy) / 0.17;
        vec2 dir = q.xy / max(length(q.xy), 0.0001);
        float rays = 0.65 + 0.8 * noise(vec3(dir * 2.6, t * 0.05)) + 0.5 * noise(vec3(dir * 8.0, r * 0.4 - t * 0.08));
        float out_ = max(r - 1.0, 0.0);
        float corona = exp(-out_ * 2.1) * max(rays, 0.0);
        c += ColorLight.rgb * corona * 0.85 + ColorAccent.rgb * exp(-out_ * 9.0) * 0.9;
        float bead = exp(-length(q.xy / 0.17 - vec2(0.72, 0.69)) * 9.0);
        float disc = smoothstep(1.0, 0.98, r);
        c = mix(c, ColorDeep.rgb * 0.06, disc) + ColorAccent.rgb * bead * 1.3;
        stars *= (1.0 - disc) * (1.0 - clamp(corona, 0.0, 1.0));
    }
    return vec4(c, stars);
}

// A spiral galaxy seen from above its disk.
vec4 spiral(vec3 d, float t, float s) {
    vec3 q = facing(d, normalize(vec3(0.25, 0.65, 0.6)));
    float haze = fbm(d * 1.7 + 9.0, 4) + 0.4;
    vec3 c = ColorDeep.rgb * (0.22 + 0.35 * haze * haze);
    float stars = 1.0;
    if (q.z > 0.0) {
        vec2 v = q.xy * spin(0.5) * vec2(1.0, 1.75) * 1.05;
        float r = length(v) + 0.0001;
        vec2 dir = v / r * spin(-log(r + 0.03) * 2.6 + t * 0.035);
        // Two arms: the angle is doubled so the pattern repeats twice per turn.
        float arm = 0.5 + 0.5 * (dir.x * dir.x - dir.y * dir.y);
        float knots = fbm(vec3(v * 7.0 * s * spin(t * 0.02), 2.0), 5);
        float body = exp(-r * 3.3) * smoothstep(1.15, 0.3, r);
        float arms = pow(arm, 2.2) * (0.75 + knots * 1.6) * body * smoothstep(0.03, 0.2, r);
        c += ColorMid.rgb * body * (1.1 + knots) * 0.9 + ColorLight.rgb * max(arms, 0.0) * 3.4;
        c += ColorAccent.rgb * (exp(-r * 13.0) * 1.1 + pow(max(arms, 0.0) * 2.2, 3.0) * 0.8);
        stars = 1.0 - 0.55 * clamp(body * 2.0, 0.0, 1.0);
    }
    return vec4(c, stars);
}

// STYLE is the position in SkyStyle.java.
vec4 sky(vec3 d, float t, float s) {
#if STYLE == 0
    return flow(d, t, s);
#elif STYLE == 1
    return nebula(d, t, s);
#elif STYLE == 2
    return aurora(d, t, s);
#elif STYLE == 3
    return galaxy(d, t, s);
#elif STYLE == 4
    return meteors(d, t, s);
#elif STYLE == 5
    return silk(d, t, s);
#elif STYLE == 6
    return inferno(d, t, s);
#elif STYLE == 7
    return tides(d, t, s);
#elif STYLE == 8
    return clouds(d, t, s);
#elif STYLE == 9
    return sunset(d, t, s);
#elif STYLE == 10
    return storm(d, t, s);
#elif STYLE == 11
    return plasma(d, t, s);
#elif STYLE == 12
    return crystal(d, t, s);
#elif STYLE == 13
    return embers(d, t, s);
#elif STYLE == 14
    return kaleidoscope(d, t, s);
#elif STYLE == 15
    return contours(d, t, s);
#elif STYLE == 16
    return marble(d, t, s);
#elif STYLE == 17
    return eclipse(d, t, s);
#elif STYLE == 18
    return spiral(d, t, s);
#endif
}

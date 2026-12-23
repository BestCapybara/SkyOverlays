// Shared by both mods, so keep to GLSL 1.20 (see noise.glsl). Needs paint.glsl, and two macros:
// READ(sampler, uv) reads a texture, IS_HAND(depth) tells the hand from the empty depth around it.
// Paints the first-person hand after it was drawn. The depth left behind by it is the mask.

const float FAR = 1000.0;

// First along one row: how far it is to the nearest hand pixel, and to the nearest one that is not.
vec2 scanRow(sampler2D depth, vec2 uv) {
    vec2 best = vec2(FAR);
    for (int i = 0; i <= 48; i++) {
        float away = float(i);
        if (away > Scan.y) break;
        float d = away * Scan.x;
        float left = IS_HAND(READ(depth, uv - vec2(d / Screen.x, 0.0)).r);
        float right = IS_HAND(READ(depth, uv + vec2(d / Screen.x, 0.0)).r);
        if (left + right > 0.5) best.x = min(best.x, d);
        if (left + right < 1.5) best.y = min(best.y, d);
    }
    return best;
}

// Then down the columns of that, which gives the true distance.
vec2 scanColumn(sampler2D rows, vec2 uv) {
    vec2 best = vec2(FAR * FAR);
    for (int i = 0; i <= 48; i++) {
        float away = float(i);
        if (away > Scan.y) break;
        float d = away * Scan.x;
        vec2 a = READ(rows, uv - vec2(0.0, d / Screen.y)).rg;
        vec2 b = READ(rows, uv + vec2(0.0, d / Screen.y)).rg;
        best = min(best, min(a * a, b * b) + d * d);
    }
    return min(sqrt(best), FAR);
}

vec3 lineColor(vec2 pixel) {
    float along = (pixel.x + pixel.y) / Screen.y * 5.0 - Extra.w * 1.5;
    if (LineA.w > 0.5) {
        return 0.6 + 0.4 * cos(along + vec3(0.0, 2.1, 4.2));
    }
    return mix(LineA.rgb, LineB.rgb, 0.5 + 0.5 * sin(along));
}

// scene: before the hand was drawn, own: after it. field: distances from scanColumn.
vec3 paintHand(vec2 pixel, float hand, vec3 scene, vec3 own, vec2 field, sampler2D picture) {
    vec3 line = lineColor(pixel);
    if (hand > 0.5) {
        vec2 q = (pixel - Screen.zw) / Screen.y;
        float t = Extra.z;
        q += Fill.w * 0.035 * vec2(sin(q.y * 11.0 + t * 0.6), sin(q.x * 9.0 - t * 0.5));
        vec2 at = fromScreen(q * Screen.y + Screen.xy * 0.5, Screen.xy, 1.0 / Fill.z);
        vec3 fill = withDetail(READ(picture, at).rgb, own, Fill.y);
        vec3 color = mix(mix(scene, own, Fill.y), fill, Fill.x);
        float rim = exp(-field.y / (4.5 * LineB.w)) * Extra.y * Extra.x;
        return min(color + line * rim, 1.0);
    }
    float d = field.x;
    float edge = Line.x > 0.0 ? 1.0 - smoothstep(Line.x, Line.x + Line.y, d) : 0.0;
    float fade = Line.z > 0.0 ? clamp(1.0 - (d - Line.x) / (Line.y + Line.z), 0.0, 1.0) : 0.0;
    float amount = max(edge, min(fade * fade * Line.w, 1.0)) * Extra.x;
    return mix(own, line, amount);
}

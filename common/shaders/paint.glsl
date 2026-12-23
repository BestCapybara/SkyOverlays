// Shared by both mods, so keep to GLSL 1.20 (see noise.glsl).
// Paints a picture of a sky onto the player.

// Where on the picture to look. It is mirrored past its edges, so there are no seams.
vec2 fromScreen(vec2 pixel, vec2 screen, float scale) {
    vec2 p = 0.5 + (pixel - screen * 0.5) / screen.y * 2.2 / scale;
    return 1.0 - abs(mod(p, 2.0) - 1.0);
}

// The place is in blocks from the player's chest, as seen on the screen. One flat picture lies over the whole player
// and moves and grows with them, so the skin, the armor and the cape always fit together.
vec2 fromBody(vec2 at, float scale) {
    vec2 p = 0.5 + at * 0.48 / scale;
    return 1.0 - abs(mod(p, 2.0) - 1.0);
}

// Keeps the light and dark parts of the original texture visible, in the colors of the sky.
vec3 withDetail(vec3 sky, vec3 own, float detail) {
    float luma = dot(own, vec3(0.299, 0.587, 0.114));
    vec3 color = sky * 1.25 * mix(1.0, 0.45 + luma, detail);
    // Bright spots keep their color instead of turning white.
    return color / max(max(color.r, max(color.g, color.b)), 1.0);
}

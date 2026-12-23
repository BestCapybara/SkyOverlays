// Must match SkyConfig.handParams (std140).
layout(std140) uniform HandPaint {
    vec4 Screen; // width, height, the point the pattern is fixed to
    vec4 Fill;   // opacity, how much of the item shows, pattern density, swirl
    vec4 Line;   // outline width and softness, glow size, glow strength
    vec4 Extra;  // outline opacity, light along the inside, pattern time, outline color time
    vec4 LineA;  // first outline color, 1 = rainbow instead
    vec4 LineB;  // second outline color, pixels per unit
    vec4 Scan;   // pixels per step, number of steps
};

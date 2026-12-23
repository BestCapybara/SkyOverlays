// Order and meaning match SkyConfig.handParams.
uniform vec4 Screen; // width, height, the point the pattern is fixed to
uniform vec4 Fill;   // opacity, how much of the item shows, pattern density, swirl
uniform vec4 Line;   // outline width and softness, glow size, glow strength
uniform vec4 Extra;  // outline opacity, light along the inside, pattern time, outline color time
uniform vec4 LineA;  // first outline color, 1 = rainbow instead
uniform vec4 LineB;  // second outline color, pixels per unit
uniform vec4 Scan;   // pixels per step, number of steps

#define READ(s, uv) texture2D(s, uv)
#define IS_HAND(depth) (depth < 1.0 ? 1.0 : 0.0)

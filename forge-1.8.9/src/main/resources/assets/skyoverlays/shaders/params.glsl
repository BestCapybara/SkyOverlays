// Order and meaning match SkyConfig.params.
uniform vec4 Timing;      // animated time, wall-clock time, pattern scale, opacity
uniform vec4 Look;        // brightness, star amount, meteor amount, 1 = glow (additive) / 0 = cover
uniform vec4 Target;      // 1/width, 1/height, width, height of the image being drawn
uniform vec4 Haze;        // fog color, how strongly it covers the horizon
uniform vec4 Edge;        // corner radius of a preview, position of the image on the screen
uniform vec4 ColorDeep;
uniform vec4 ColorMid;
uniform vec4 ColorLight;
uniform vec4 ColorAccent;

varying vec3 viewDir;

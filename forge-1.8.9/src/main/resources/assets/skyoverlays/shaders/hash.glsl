// GLSL 1.20 has no integer mixing, so this scrambles with fractions instead.
vec3 hash3(ivec3 v) {
    vec3 p = fract(vec3(v) * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.xxy + p.yxx) * p.zyx);
}

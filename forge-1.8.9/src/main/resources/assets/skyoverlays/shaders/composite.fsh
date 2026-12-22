uniform sampler2D BaseSampler;

void main() {
    vec3 d = normalize(viewDir);
    float pixel = max(length(fwidth(d)) * 0.7, 0.0002);
    vec2 at = gl_FragCoord.xy - Edge.yz;
    vec3 color = finish(d, texture2D(BaseSampler, at * Target.xy), pixel);
    float opacity = Timing.w * corners(at);
    gl_FragColor = vec4(color * opacity, opacity * (1.0 - Look.w));
}

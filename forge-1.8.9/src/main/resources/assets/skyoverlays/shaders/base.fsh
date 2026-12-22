void main() {
    vec4 color = sky(normalize(viewDir), Timing.x, Timing.z);
    gl_FragColor = vec4(max(color.rgb, 0.0), clamp(color.a, 0.0, 1.0));
}

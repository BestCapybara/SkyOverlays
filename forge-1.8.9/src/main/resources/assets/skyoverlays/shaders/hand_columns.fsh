uniform sampler2D Source;

void main() {
    gl_FragColor = vec4(scanColumn(Source, gl_FragCoord.xy / floor(Screen.xy / Scan.x)), 0.0, 1.0);
}

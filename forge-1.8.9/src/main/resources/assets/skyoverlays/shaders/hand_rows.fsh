uniform sampler2D Source;

void main() {
    gl_FragColor = vec4(scanRow(Source, gl_FragCoord.xy * Scan.x / Screen.xy), 0.0, 1.0);
}

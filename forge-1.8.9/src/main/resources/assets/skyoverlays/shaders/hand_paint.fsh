uniform sampler2D Scene;
uniform sampler2D Hand;
uniform sampler2D HandDepth;
uniform sampler2D Field;
uniform sampler2D SkyPicture;

void main() {
    vec2 uv = gl_FragCoord.xy / Screen.xy;
    vec2 field = Extra.x > 0.0 ? texture2D(Field, gl_FragCoord.xy / (Scan.x * floor(Screen.xy / Scan.x))).rg : vec2(FAR);
    vec4 own = texture2D(Hand, uv);
    float hand = IS_HAND(texture2D(HandDepth, uv).r);
    gl_FragColor = vec4(paintHand(gl_FragCoord.xy, hand, texture2D(Scene, uv).rgb, own.rgb, field, SkyPicture), own.a);
}

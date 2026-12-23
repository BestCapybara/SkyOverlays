uniform sampler2D Own;
uniform sampler2D SkyPicture;
uniform vec4 Paint;   // texture detail, pattern size, 1 = fixed to the screen, 1 = glow
uniform vec2 ScreenSize;
uniform vec3 Body;    // the player's chest on the screen, and the pixels per block there
uniform vec4 Outline; // color, 1 = draw only that
uniform float Hurt;

varying vec2 texCoord;
varying vec3 light;

void main() {
    // The enchantment shine moves its texture with this matrix. It would be painted over everything, so leave it out.
    if (abs(gl_TextureMatrix[0][0][0] - 1.0) > 0.01) discard;
    vec4 own = texture2D(Own, texCoord);
    if (own.a < 0.1) discard;
    vec2 at = Paint.z > 0.5 ? fromScreen(gl_FragCoord.xy, ScreenSize, Paint.y) : fromBody((gl_FragCoord.xy - Body.xy) / Body.z, Paint.y);
    vec3 color = withDetail(texture2D(SkyPicture, at).rgb, own.rgb, Paint.x) * light;
    color = mix(color, vec3(1.0, 0.0, 0.0), Hurt);
    gl_FragColor = vec4(mix(color, Outline.rgb, Outline.a), 1.0);
}

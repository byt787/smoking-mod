#version 330

#moj_import <minecraft:globals.glsl>

uniform sampler2D InSampler;

in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform HighConfig {
    float Amount;
};

out vec4 fragColor;

vec3 hue(float h) {
    return 0.5 + 0.5 * cos(6.2831853 * (h + vec3(0.0, 0.33, 0.67)));
}

void main() {
    // GameTime zählt einen Minecraft-Tag (1200 Sekunden) von 0 bis 1.
    float time = GameTime * 1200.0;
    float aspect = OutSize.x / OutSize.y;

    // Bild atmet, dreht sich leicht und schlägt weiche Wellen.
    vec2 p = texCoord - 0.5;
    p *= 1.0 - Amount * (0.06 + 0.02 * sin(time * 0.8));
    float angle = Amount * 0.035 * sin(time * 0.55);
    p.x *= aspect;
    p = mat2(cos(angle), -sin(angle), sin(angle), cos(angle)) * p;
    p.x /= aspect;
    p += Amount * 0.007 * vec2(sin(texCoord.y * 9.0 + time * 1.6), cos(texCoord.x * 8.0 + time * 1.2));

    // Farbsäume zum Rand hin
    vec2 shift = p * Amount * (0.018 + 0.008 * sin(time * 1.1));
    vec2 uv = p + 0.5;
    vec3 color = vec3(
        texture(InSampler, uv + shift).r,
        texture(InSampler, uv).g,
        texture(InSampler, uv - shift).b);

    // Weiches Leuchten heller Stellen
    vec3 glow = vec3(0.0);
    for (int i = 0; i < 8; i++) {
        float a = 0.7853982 * float(i);
        vec3 s = texture(InSampler, uv + vec2(cos(a) / aspect, sin(a)) * 0.012).rgb;
        glow += max(s - 0.55, 0.0);
    }
    color += glow * 0.09 * Amount;

    // Kräftigere Farben und ein wandernder Farbschimmer
    float luma = dot(color, vec3(0.3, 0.59, 0.11));
    color = mix(vec3(luma), color, 1.0 + 0.55 * Amount);
    vec3 tint = hue(time * 0.04 + length(p) * 0.6);
    color = mix(color, color * (0.65 + 0.7 * tint), 0.45 * Amount);
    color *= 1.0 - Amount * 0.55 * smoothstep(0.35, 0.85, length(p * vec2(1.1, 1.0)));

    fragColor = vec4(color, 1.0);
}

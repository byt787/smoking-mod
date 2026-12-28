#version 330

#moj_import <minecraft:globals.glsl>

uniform sampler2D InSampler;
uniform sampler2D LastSampler;

in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
    vec2 LastSize;
};

layout(std140) uniform HighConfig {
    float Amount;
};

out vec4 fragColor;

void main() {
    float time = GameTime * 1200.0;
    vec2 p = texCoord - 0.5;

    // Das Bild treibt ganz langsam, wie unter Wasser.
    vec2 uv = 0.5 + p * (1.0 - Amount * 0.03 * (1.0 + sin(time * 0.35)));
    uv += Amount * 0.003 * vec2(sin(texCoord.y * 5.0 + time * 0.5), cos(texCoord.x * 4.0 + time * 0.4));
    vec3 color = texture(InSampler, uv).rgb;

    // Kühle, etwas entsättigte Farben mit dunklem Rand
    float luma = dot(color, vec3(0.3, 0.59, 0.11));
    color = mix(color, mix(vec3(luma), color, 0.6) * vec3(0.9, 0.98, 1.16), Amount);
    color *= 1.0 - Amount * 0.5 * smoothstep(0.3, 0.8, length(p));

    // Das letzte Bild bleibt lange stehen und wächst leicht, so zieht jede Bewegung Schlieren.
    vec4 last = texture(LastSampler, 0.5 + p * (1.0 - 0.004 * Amount));
    float keep = last.a > 0.5 ? 0.9 * smoothstep(0.0, 0.7, Amount) : 0.0;
    fragColor = vec4(mix(color, last.rgb, keep), 1.0);
}

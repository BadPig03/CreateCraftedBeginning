#version 150

in vec3 Position;
in vec4 Color;
in ivec2 UV2;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec2 beamPoint;
out float beamWidth;
out float pathFraction;
flat out int endFace;
flat out int shell;
flat out int hitsBlock;
flat out float fluxBrightness;

float positiveHalf(uint bits, uint mantissaBits) {
    uint exponent = bits >> mantissaBits;
    float fraction = float(bits & ((1u << mantissaBits) - 1u)) / float(1u << mantissaBits);
    if (exponent == 0u) {
        return exp2(-14.0) * fraction;
    }
    return exp2(float(exponent) - 15.0) * (1.0 + fraction);
}

void main() {
    vec4 view = ModelViewMat * vec4(Position, 1.0);
    fluxBrightness = float(UV2.x) / 256.0;
    shell = UV2.y & 7;
    hitsBlock = (UV2.y & 8) != 0 ? 1 : 0;
    uvec4 bytes = uvec4(round(Color * 255.0));
    uint ink = bytes.x | (bytes.y << 8u) | (bytes.z << 16u) | (bytes.w << 24u);
    vec2 uv = vec2(ink & 31u, (ink >> 5u) & 31u) / 31.0 - 0.5;
    beamWidth = positiveHalf(ink >> 20u, 7u);
    uint station = (ink >> 10u) & 1023u;
    endFace = station == 1023u ? 1 : 0;
    pathFraction = float(station) / 1022.0;
    beamPoint = uv * beamWidth;
    if (endFace != 0) {
        view.xyz -= normalize(view.xyz) * 0.0005;
    }
    gl_Position = ProjMat * view;
}

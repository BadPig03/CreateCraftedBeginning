#version 150

uniform sampler2D Shells;
uniform sampler2D Core;
uniform sampler2D Highlight;
uniform sampler2D NearDepth;
uniform ivec2 SourceOffset;

out vec4 surface;

float packBytes(vec3 channels) {
    return dot(round(channels * 255.0), vec3(1, 256, 65536));
}

void main() {
    ivec2 pixel = ivec2(gl_FragCoord.xy) + SourceOffset;
    vec4 shells = texelFetch(Shells, pixel, 0);
    vec2 beam = texelFetch(Core, pixel, 0).rg;
    vec4 cap = texelFetch(Highlight, pixel, 0);
    float width = beam.g / max(1.0 - beam.g, 1.0 / 255.0);
    float detail = cap.a > 0.0 ? packBytes(cap.rgb) : -width;
    surface = vec4(texelFetch(NearDepth, pixel, 0).r, packBytes(shells.rgb), packBytes(vec3(shells.a, beam.r, cap.a)), detail);
}

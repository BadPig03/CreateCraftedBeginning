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
    float depth = texelFetch(NearDepth, pixel, 0).r;
    if (depth <= 0.0) {
        surface = vec4(0);
        return;
    }

    vec4 shells = texelFetch(Shells, pixel, 0);
    vec4 beam = texelFetch(Core, pixel, 0);
    vec4 cap = texelFetch(Highlight, pixel, 0);
    float detail = cap.a > 0.0 ? packBytes(cap.rgb) : -packBytes(beam.gba);
    surface = vec4(depth, packBytes(shells.rgb), packBytes(vec3(shells.a, beam.r, cap.a)), detail);
}

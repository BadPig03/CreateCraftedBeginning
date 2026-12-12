#version 150

uniform sampler2D BeamDepth;
uniform int UseBeamDepth;

in float opacity;
in float fog;
out vec4 fragColor;

void main() {
    if (UseBeamDepth != 0 && texelFetch(BeamDepth, ivec2(gl_FragCoord.xy), 0).g > gl_FragCoord.w) {
        discard;
    }
    fragColor = vec4(1.0, 254.0 / 255.0, 244.0 / 255.0, opacity) * fog;
}

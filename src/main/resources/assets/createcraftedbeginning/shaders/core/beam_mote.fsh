#version 150

#moj_import <createcraftedbeginning:beam_depth.glsl>

uniform int UseBeamDepth;

in float opacity;
in float fog;
out vec4 fragColor;

void main() {
    if (UseBeamDepth != 0 && behindBeam()) {
        discard;
    }
    fragColor = vec4(1.0, 254.0 / 255.0, 244.0 / 255.0, opacity) * fog;
}

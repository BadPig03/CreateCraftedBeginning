#version 150

#moj_import <createcraftedbeginning:beam_color.glsl>

out vec4 fragColor;

void main() {
    fragColor = beamColor();
}

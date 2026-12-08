#version 150

#moj_import <createcraftedbeginning:beam_color.glsl>

out vec4 coverage[4];

void main() {
    vec4 color = beamColor();
    coverage[0] = endFace == 0 && shell == 0 ? color : vec4(0);
    coverage[1] = endFace == 0 && shell == 1 ? color : vec4(0);
    coverage[2] = endFace == 0 && shell == 2 ? color : vec4(0);
    coverage[3] = endFace != 0 ? color : vec4(0);
}

#version 150

#moj_import <createcraftedbeginning:beam_color.glsl>

out vec4 coverage[4];

void main() {
    vec4 color = beamColor();
    coverage[0] = vec4(0);
    coverage[1] = vec4(0);
    coverage[2] = vec4(0);
    coverage[3] = vec4(0);
    if (endFace != 0) {
        coverage[2] = color;
    } else if (shell == 4) {
        coverage[1].r = color.a;
    } else {
        coverage[0][shell] = color.a;
    }
    if (color.a >= 0.5 / 255.0) {
        coverage[3].r = gl_FragCoord.w;
    }
}

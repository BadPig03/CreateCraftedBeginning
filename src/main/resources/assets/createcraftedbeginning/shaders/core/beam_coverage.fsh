#version 150

#moj_import <createcraftedbeginning:beam_color.glsl>

const float visibleAlpha = 0.5 / 255.0;
const float opaqueAlpha = 254.5 / 255.0;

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
    if (color.a >= visibleAlpha) {
        coverage[1].g = beamWidth / (1.0 + beamWidth);
        coverage[3].r = gl_FragCoord.w;
    }
    if (CloudForeground == 0 && color.a >= opaqueAlpha) {
        coverage[3].g = gl_FragCoord.w;
    }
}

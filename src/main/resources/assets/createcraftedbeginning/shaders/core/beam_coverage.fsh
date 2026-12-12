#version 150

#moj_import <createcraftedbeginning:beam_color.glsl>

const float visibleAlpha = 0.5 / 255.0;
const float opaqueAlpha = 254.5 / 255.0;

uniform vec4 MirrorLinks;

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
        vec2 nearMirror = vec2(step(pathFraction, MirrorLinks.x), step(MirrorLinks.y, pathFraction));
        coverage[1].ba = (2.0 * MirrorLinks.zw + nearMirror) / 255.0;
        coverage[3].r = gl_FragCoord.w;
    }
    if (CloudForeground == 0 && color.a >= opaqueAlpha) {
        coverage[3].g = gl_FragCoord.w;
    }
}

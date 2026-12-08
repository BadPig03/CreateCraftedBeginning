#moj_import <createcraftedbeginning:beam_palette.glsl>
#moj_import <createcraftedbeginning:impact_layers.glsl>

#moj_import <createcraftedbeginning:cloud_depth.glsl>

in vec2 beamPoint;
in float beamWidth;
in float pathFraction;
flat in int endFace;
flat in int shell;
flat in int hitsBlock;
flat in float fluxBrightness;

vec4 beamColor() {
    if (behindCloud()) {
        discard;
    }

    float standardBrightness = min(fluxBrightness, 1.0);
    if (endFace != 0) {
        float edge = 2.0 * max(abs(beamPoint.x), abs(beamPoint.y)) / beamWidth;
        vec3 base = bodyAlpha * (min(1.0, 0.0625 / beamWidth) * standardBrightness);
        return highlight(base, capLayers(edge, beamWidth, standardBrightness));
    }

    float widthGain = min(1.0, 0.0625 / max(beamWidth, 1e-6));
    float gain = widthGain * (shell == 4 ? standardBrightness : fluxBrightness);
    float end = hitsBlock != 0 ? blockHitFadeEnd[shell] : fadeEnd[shell];
    float fade = 1.0 - smoothstep(fadeStart[shell], end, pathFraction);
    return vec4(shellTint[shell], min(1.0, shellOpacity[shell] * gain) * fade);
}

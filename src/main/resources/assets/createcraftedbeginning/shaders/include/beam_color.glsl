#moj_import <createcraftedbeginning:impact_layers.glsl>

#moj_import <createcraftedbeginning:cloud_depth.glsl>

in vec3 beamPoint;
in float beamWidth;
in float remainingRange;
flat in int endFace;
flat in int shell;
flat in float fluxBrightness;

vec4 beamColor() {
    if (behindCloud()) {
        discard;
    }

    if (remainingRange <= 0.0) {
        discard;
    }
    float standardBrightness = min(fluxBrightness, 1.0);
    if (endFace != 0) {
        float edge = 2.0 * max(abs(beamPoint.x), abs(beamPoint.y)) / beamWidth;
        vec3 base = bodyAlpha * (min(1.0, 0.0625 / beamWidth) * standardBrightness);
        return highlight(base, capLayers(edge, beamWidth, standardBrightness));
    }

    const vec4 outer = vec4(255, 218, 175, 20);
    const vec4 middle = vec4(255, 255, 242, 88);
    float strength = min(1.0, 0.0625 / max(beamWidth, 1e-6));
    float exposure = strength * standardBrightness;
    float haloExposure = strength * fluxBrightness;
    vec2 haloAlpha = min(vec2(1.0), vec2(outer.a, middle.a) / 255.0 * haloExposure);
    float alpha = shell == 0 ? haloAlpha.x : shell == 1 ? haloAlpha.y : (216.0 / 255.0) * exposure;
    vec3 color = shell == 0 ? outer.rgb : shell == 1 ? middle.rgb : vec3(255);
    vec4 body = vec4(color / 255.0, alpha);
    if (remainingRange >= 1.0) {
        return body;
    }

    float outside = shell == 0 ? 0.0 : haloAlpha.x;
    if (shell == 2) {
        outside += (1.0 - outside) * haloAlpha.y;
    }
    outside = min(outside, 254.0 / 255.0);
    body.a *= remainingRange * (1.0 - outside) / (1.0 - remainingRange * outside);
    return body;
}

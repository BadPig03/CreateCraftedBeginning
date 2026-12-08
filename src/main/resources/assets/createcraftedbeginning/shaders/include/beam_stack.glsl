#moj_import <createcraftedbeginning:beam_palette.glsl>

vec4 over(vec4 front, vec4 back) {
    return vec4(front.rgb * front.a, front.a) + (1.0 - front.a) * back;
}

vec4 beamStack(vec4 shells, float core, vec4 highlight) {
    vec4 body = vec4(0);
    for (int i = 0; i < 4; ++i) {
        body = over(vec4(shellTint[i], shells[i]), body);
    }
    return over(highlight, over(vec4(shellTint[4], core), body));
}

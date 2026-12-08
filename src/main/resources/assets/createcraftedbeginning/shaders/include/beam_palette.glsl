const vec3 shellTint[5] = vec3[5](
    vec3(255, 222, 172) / 255.0,
    vec3(255, 209, 140) / 255.0,
    vec3(255, 197, 104) / 255.0,
    vec3(255, 188, 50) / 255.0,
    vec3(1.0)
);
const float shellOpacity[5] = float[5](0.04, 0.11, 0.23, 0.65, 1.0);
const float fadeStart[5] = float[5](0.49, 0.51, 0.53, 0.55, 0.35);
const float fadeEnd[5] = float[5](1.0, 1.0, 1.0, 1.0, 0.60);
const float blockHitFadeEnd[5] = float[5](1.0, 1.0, 1.20, 1.30, 0.60);

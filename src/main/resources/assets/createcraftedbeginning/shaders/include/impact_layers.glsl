const vec3 bodyAlpha = vec3(20.0, 88.0, 216.0) / 255.0;
const vec3 capScale = vec3(1.04, 1.0, 0.85);
const vec3 capAlpha = vec3(72.0, 142.0, 220.0) / 255.0;

vec3 capLayers(float edge, float width, float exposure) {
    float strength = min(1.0, exposure * 0.0625 / max(0.03125, width / 1.6));
    return clamp((1.0 - edge / capScale) / 0.35, 0.0, 1.0) * capAlpha * strength;
}

vec4 stack(vec3 layers) {
    vec3 weight = layers * vec3((1.0 - layers.y) * (1.0 - layers.z), 1.0 - layers.z, 1.0);
    return vec4(weight.x * vec3(255, 218, 175) / 255.0 + weight.y * vec3(255, 255, 242) / 255.0 + weight.z, dot(weight, vec3(1)));
}

vec4 highlight(vec3 base, vec3 effect) {
    vec4 before = stack(base);
    vec4 after = stack(max(base, effect));
    if (after.a <= before.a) {
        return vec4(0);
    }
    float alpha = (after.a - before.a) / (1.0 - before.a);
    return vec4((after.rgb - before.rgb * (1.0 - alpha)) / alpha, alpha);
}

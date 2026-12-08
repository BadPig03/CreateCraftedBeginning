#version 150

#moj_import <createcraftedbeginning:impact_layers.glsl>
#moj_import <createcraftedbeginning:cloud_depth.glsl>

uniform float GameTime;

in vec2 spot;
in vec3 local;
in vec3 viewPoint;
flat in vec3 profile;
flat in float exposure;
in float contactVisibility;
out vec4 fragColor;

mat3 frame(vec3 dx, vec3 dy) {
    vec3 x = normalize(dx);
    vec3 z = normalize(cross(dx, dy));
    return mat3(x, cross(z, x), z);
}

bool inside(float margin, float rate, inout vec2 interval) {
    if (abs(rate) < 1e-7) {
        return margin >= 0.0;
    }
    float t = -margin / rate;
    if (rate > 0.0) {
        interval.x = max(interval.x, t);
    } else {
        interval.y = min(interval.y, t);
    }
    return interval.x <= interval.y;
}

float coverage(vec3 ray, float scale, float width, float slope) {
    vec2 t = vec2(0.0, length(viewPoint));
    float halfWidth = scale * (width + slope * local.z);
    float rate = scale * slope * ray.z;
    if (!inside(-local.z, -ray.z, t) || !inside(profile.z + local.z, ray.z, t)
            || !inside(halfWidth - local.x, rate - ray.x, t) || !inside(halfWidth + local.x, rate + ray.x, t)
            || !inside(halfWidth - local.y, rate - ray.y, t) || !inside(halfWidth + local.y, rate + ray.y, t)) {
        return 0.0;
    }
    float z = local.z + t.y * ray.z;
    return min(1.0, 0.0625 / max(0.0625, abs(profile.x + profile.y * z)));
}

float bodyCoverage(vec3 ray, float scale) {
    if (profile.y == 0.0) {
        return coverage(ray, scale, max(0.03125, abs(profile.x)), 0.0);
    }
    return max(coverage(ray, scale, profile.x, profile.y), coverage(ray, scale, -profile.x, -profile.y));
}

float seamNoise(vec2 p, float tick) {
    vec3 h = fract(vec3(p, tick) * vec3(0.1031, 0.1030, 0.0973));
    h += dot(h, h.yzx + 33.33);
    return fract((h.x + h.y) * h.z);
}

float seamGrain(vec2 p, float tick) {
    vec2 cell = floor(p);
    vec2 w = smoothstep(0.0, 1.0, fract(p));
    return mix(mix(seamNoise(cell, tick), seamNoise(cell + vec2(1.0, 0.0), tick), w.x),
               mix(seamNoise(cell + vec2(0.0, 1.0), tick), seamNoise(cell + vec2(1.0), tick), w.x), w.y);
}

vec4 contactBand(float layer) {
    const float widthScales[5] = float[5](1.0, 0.70, 0.50, 0.35, 0.25);
    float widthScale = widthScales[int(layer)];
    vec2 grainUV = local.xy * (15.0 * widthScale);
    float time = GameTime * 6000.0;
    float shimmer = mix(seamGrain(grainUV, floor(time)), seamGrain(grainUV, mod(floor(time) + 1.0, 6000.0)), smoothstep(0.0, 1.0, fract(time)));

    float depth = max(0.0, -local.z);
    float white = 1.0 - smoothstep(0.024, 0.083, depth);
    float bloom = 1.0 - smoothstep(0.025, 0.25, depth);
    float strength = min(1.0, exposure * 0.0625 / max(0.0625, abs(profile.x) * 0.7));
    float alpha = mix(bloom * (0.27 + 0.41 * shimmer) * (0.80 + layer * 0.05), 0.95 + 0.05 * shimmer, white);
    vec3 tone = mix(vec3(1.0, 0.94, 0.84), vec3(1.0, 1.0, 0.99), white);
    return vec4(tone, alpha * strength);
}

void main() {
    if (contactVisibility <= 0.0 || behindCloud()) {
        discard;
    }
    if (profile.z < 0.0) {
        if (profile.z != -6.0) {
            fragColor = contactBand(-1.0 - profile.z);
            fragColor.a *= contactVisibility;
            return;
        }
        float r2 = dot(local.xy, local.xy);
        if (r2 >= 1.0) {
            discard;
        }
        float hot = exp(-7.0 * r2);
        float haze = exp(-3.0 * r2) * (1.0 - smoothstep(0.65, 1.0, r2));
        float strength = min(1.0, exposure * 0.0625 / max(0.0625, abs(profile.x) * 0.7));
        fragColor = vec4(mix(vec3(1.0, 0.93, 0.82), vec3(1.0, 1.0, 0.985), hot), (0.66 * hot + 0.23 * haze) * strength * contactVisibility);
        return;
    }

    vec3 dx = dFdx(viewPoint);
    vec3 dy = dFdy(viewPoint);
    vec3 eye = normalize(-viewPoint);
    mat3 viewFrame = frame(dx, dy);
    vec3 ray = frame(dFdx(local), dFdy(local)) * transpose(viewFrame) * eye;
    vec3 normal = viewFrame[2];
    float facing = dot(eye, normal);
    vec3 shift = 0.004 * (eye / max(facing, 1e-6) - normal);
    vec3 area = cross(dx, dy);
    vec2 step = vec2(dot(cross(shift, dy), area), dot(cross(dx, shift), area)) / dot(area, area);
    vec2 uv = abs(spot + dFdx(spot) * step.x + dFdy(spot) * step.y);
    float octagon = max(uv.x, uv.y) + 0.41421356 * min(uv.x, uv.y);
    if (octagon >= 1.0) {
        discard;
    }
    float width = profile.y == 0.0 ? max(0.03125, abs(profile.x)) : abs(profile.x);
    float strength = min(1.0, exposure * 0.0625 / max(0.03125, abs(profile.x) / 2.5));
    vec3 wall = clamp(1.0 - octagon * vec3(1.0, 1.4 / 0.9, 1.4 / 0.45), 0.0, 1.0) * vec3(100, 190, 255) / 255.0 * strength;
    vec3 base = bodyAlpha * exposure * vec3(bodyCoverage(ray, 2.0), bodyCoverage(ray, 1.25), bodyCoverage(ray, 0.5));
    if (width > 0.0 && abs(ray.z) > 1e-6) {
        vec2 cap = local.xy - ray.xy * (local.z + 0.002) / ray.z;
        float edge = 2.0 * max(abs(cap.x), abs(cap.y)) / width;
        if (-(local.z + 0.002) / ray.z >= -1e-6) {
            base = max(base, capLayers(edge, abs(profile.x), exposure));
        }
    }
    fragColor = highlight(base, wall);
    fragColor.a *= contactVisibility;
}

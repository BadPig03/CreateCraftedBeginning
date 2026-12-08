#version 150

#moj_import <createcraftedbeginning:beam_stack.glsl>

uniform sampler2D Surfaces;
uniform ivec2 TileOrigin;
uniform ivec2 TileSize;
uniform int Columns;
uniform int SurfaceCount;

out vec4 fragColor;

vec3 unpackBytes(float value) {
    uint bits = uint(value);
    return vec3(bits & 255u, (bits >> 8u) & 255u, bits >> 16u) / 255.0;
}

void main() {
    ivec2 local = ivec2(gl_FragCoord.xy) - TileOrigin;
    ivec2 stride = TileSize + ivec2(0, 1);
    float previous = 0.0;
    int previousRank = -1;
    int family = -1;
    vec4 shells = vec4(0);
    float core = 0.0;
    vec4 cap = vec4(0);
    vec4 result = vec4(0);
    for (int pass = 0; pass < SurfaceCount; ++pass) {
        vec4 nearest = vec4(0);
        int rank = -1;
        int nextFamily = -1;
        for (int i = 0; i < SurfaceCount; ++i) {
            ivec2 origin = ivec2(i % Columns, i / Columns) * stride;
            vec4 candidate = texelFetch(Surfaces, origin + local, 0);
            float depth = candidate.x;
            if (depth <= 0.0 || depth < nearest.x || (pass > 0 && depth > previous)) {
                continue;
            }
            ivec2 key = ivec2(texelFetch(Surfaces, origin + ivec2(0, TileSize.y), 0).rg);
            if ((depth == previous && key.y <= previousRank) || (depth == nearest.x && key.y >= rank)) {
                continue;
            }
            nearest = candidate;
            nextFamily = key.x;
            rank = key.y;
        }
        if (nextFamily < 0) {
            break;
        }
        if (family != nextFamily) {
            result += (1.0 - result.a) * beamStack(shells, core, cap);
            if (result.a >= 1.0) {
                fragColor = result;
                return;
            }
            family = nextFamily;
            shells = vec4(0);
            core = 0.0;
            cap = vec4(0);
        }
        vec3 inner = unpackBytes(nearest.z);
        shells = max(shells, vec4(unpackBytes(nearest.y), inner.x));
        core = max(core, inner.y);
        cap = max(cap, vec4(unpackBytes(nearest.w), inner.z));
        previous = nearest.x;
        previousRank = rank;
    }
    fragColor = result + (1.0 - result.a) * beamStack(shells, core, cap);
}

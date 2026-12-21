#version 150

#moj_import <createcraftedbeginning:beam_stack.glsl>

uniform sampler2D Surfaces;
uniform ivec2 TileOrigin;
uniform ivec2 TileSize;
uniform int Columns;
uniform int SurfaceCount;

out vec4 fragColor;

struct Beam {
    vec4 shells;
    float core;
    vec4 cap;
    float depth;
    float width;
};

const Beam emptyBeam = Beam(vec4(0), 0.0, vec4(0), 0.0, 0.0);
const ivec2 noMirror = ivec2(-1, -2);
const float coreRadius = 0.5;
const float haloRadius = 2.0;

vec3 unpackBytes(float value) {
    uint bits = uint(value);
    return vec3(bits & 255u, (bits >> 8u) & 255u, bits >> 16u) / 255.0;
}

float overlap(Beam beam, float nextDepth, float nextWidth) {
    float width = min(beam.width, nextWidth);
    if (width <= 0.0) {
        return 0.0;
    }
    return 1.0 - smoothstep(coreRadius * width, haloRadius * width, nextDepth - beam.depth);
}

ivec2 mirrorLinks(uint detail) {
    uint entry = (detail >> 8u) & 255u;
    uint exitSide = detail >> 16u;
    int run = int((entry >> 1u) | ((exitSide >> 1u) << 7u));
    return ivec2((entry & 1u) != 0u ? run : noMirror.x, (exitSide & 1u) != 0u ? run + 1 : noMirror.y);
}

void compose(Beam beam, float contact, inout vec4 sharedGlow, inout vec4 result) {
    vec4 layer = beamStack(beam.shells, beam.core, beam.cap);
    float transmission = 1.0 - result.a;
    result += transmission * layer;
    if (beam.cap.a > 0.0 || (contact == 0.0 && sharedGlow == vec4(0))) {
        sharedGlow = vec4(0);
        return;
    }

    float inner = beam.core;
    for (int i = 3; i >= 0; --i) {
        float lifted = sharedGlow[i] * inner;
        result.rgb += lifted * (shellTint[i + 1] - shellTint[i]);
        sharedGlow[i] = contact * (sharedGlow[i] - lifted + transmission * (layer.a - inner));
        inner += (1.0 - inner) * beam.shells[i];
    }
}

void main() {
    ivec2 local = ivec2(gl_FragCoord.xy) - TileOrigin;
    ivec2 stride = TileSize + ivec2(0, 1);
    float previous = 0.0;
    int previousRank = -1;
    int family = -1;
    ivec2 links = noMirror;
    Beam beam = emptyBeam;
    vec4 sharedGlow = vec4(0);
    vec4 result = vec4(0);
    for (int pass = 0; pass < SurfaceCount; ++pass) {
        vec4 nearest = vec4(0);
        int rank = -1;
        bool more = false;
        for (int i = 0; i < SurfaceCount; ++i) {
            ivec2 origin = ivec2(i % Columns, i / Columns) * stride;
            vec4 candidate = texelFetch(Surfaces, origin + local, 0);
            float depth = candidate.x;
            if (depth <= 0.0 || (pass > 0 && depth > previous) || (depth == previous && i <= previousRank)) {
                continue;
            }

            more = more || rank >= 0;
            if (depth <= nearest.x) {
                continue;
            }

            nearest = candidate;
            rank = i;
        }
        if (rank < 0) {
            break;
        }

        ivec2 header = ivec2(rank % Columns, rank / Columns) * stride + ivec2(0, TileSize.y);
        int nextFamily = int(texelFetch(Surfaces, header, 0).r);
        uint detail = uint(max(-nearest.w, 0.0));
        ivec2 nextLinks = mirrorLinks(detail);
        if (family != nextFamily && links.x != nextLinks.y && links.y != nextLinks.x) {
            float depth = 1.0 / nearest.x;
            float fraction = float(detail & 255u) / 255.0;
            float width = fraction / max(1.0 - fraction, 1.0 / 255.0);
            if (family >= 0) {
                compose(beam, overlap(beam, depth, width), sharedGlow, result);
                if (result.a >= 1.0 && sharedGlow == vec4(0)) {
                    fragColor = result;
                    return;
                }
            }
            beam = emptyBeam;
            beam.depth = depth;
            beam.width = width;
        }
        family = nextFamily;
        links = nextLinks;
        vec3 inner = unpackBytes(nearest.z);
        beam.shells = max(beam.shells, vec4(unpackBytes(nearest.y), inner.x));
        beam.core = max(beam.core, inner.y);
        if (inner.z > 0.0) {
            beam.cap = max(beam.cap, vec4(unpackBytes(nearest.w), inner.z));
            beam.width = 0.0;
        }
        previous = nearest.x;
        previousRank = rank;
        if (!more) {
            break;
        }
    }
    compose(beam, 0.0, sharedGlow, result);
    fragColor = result;
}

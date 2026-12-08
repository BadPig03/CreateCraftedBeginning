#version 150

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
out vec2 spot;
out vec3 local;
out vec3 viewPoint;
flat out vec3 profile;
flat out float exposure;
out float contactVisibility;

float halfValue(int bits) {
    int exponent = (bits >> 10) & 31;
    float fraction = float(bits & 1023) / 1024.0;
    float value = exponent == 0 ? exp2(-14.0) * fraction : exp2(float(exponent - 15)) * (1.0 + fraction);
    return (bits & 32768) == 0 ? value : -value;
}

void main() {
    uvec4 bytes = uvec4(round(Color * 255.0));
    uint ink = bytes.x | (bytes.y << 8u) | (bytes.z << 16u) | (bytes.w << 24u);
    spot = vec2(ink & 2047u, (ink >> 11u) & 2047u) / 511.0 - 2.0;
    exposure = float(ink >> 22u) / 256.0;
    local = vec3(halfValue(UV1.x), halfValue(UV1.y), halfValue(UV2.x));
    profile = vec3(halfValue(UV2.y), UV0.y, UV0.x);
    vec4 view = ModelViewMat * vec4(Position, 1.0);
    contactVisibility = 1.0;
    if (dot(Normal, Normal) > 0.0) {
        vec3 ray = ProjMat[3][3] == 0.0 ? normalize(view.xyz) : vec3(0.0, 0.0, -1.0);
        float alignment = dot(ray, normalize(mat3(ModelViewMat) * Normal));
        contactVisibility = 1.0 - smoothstep(cos(radians(80.0)), cos(radians(40.0)), alignment);
    }
    if (UV0.x == -4.0) {
        view.xy += local.xy * UV0.y * length(ModelViewMat[0].xyz);
    }
    viewPoint = view.xyz;
    view.xyz -= normalize(view.xyz) * 0.0003;
    gl_Position = ProjMat * view;
}

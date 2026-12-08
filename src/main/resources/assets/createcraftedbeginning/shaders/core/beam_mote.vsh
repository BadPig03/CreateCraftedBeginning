#version 150

#moj_import <fog.glsl>

in vec3 Position;
in vec2 UV0;
in vec4 Color;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

uniform float FogStart;
uniform float FogEnd;
uniform int FogShape;

out float opacity;
out float fog;

void main() {
    vec4 view = ModelViewMat * vec4(Position, 1.0);
    view.xy += UV0 * (255.0 / 8192.0 * Color.r);
    fog = Color.g == 0.0 ? 1.0 : linear_fog_fade(fog_distance(Position, FogShape), FogStart, FogEnd);
    opacity = Color.a;
    gl_Position = ProjMat * view;
}

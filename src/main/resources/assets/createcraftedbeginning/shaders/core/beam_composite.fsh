#version 150

uniform sampler2D Outer;
uniform sampler2D Middle;
uniform sampler2D Core;
uniform sampler2D Highlight;

out vec4 fragColor;

vec4 over(vec4 front, vec4 back) {
    return vec4(front.rgb * front.a, front.a) + (1.0 - front.a) * back;
}

void main() {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    vec4 body = over(texelFetch(Outer, pixel, 0), vec4(0));
    body = over(texelFetch(Middle, pixel, 0), body);
    body = over(texelFetch(Core, pixel, 0), body);
    fragColor = over(texelFetch(Highlight, pixel, 0), body);
}

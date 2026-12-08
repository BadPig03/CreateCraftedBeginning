#version 150

#moj_import <createcraftedbeginning:beam_stack.glsl>

uniform sampler2D Shells;
uniform sampler2D Core;
uniform sampler2D Highlight;

out vec4 fragColor;

void main() {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    fragColor = beamStack(texelFetch(Shells, pixel, 0), texelFetch(Core, pixel, 0).r, texelFetch(Highlight, pixel, 0));
}

#version 150

#define main vanillaParticle
#moj_import <minecraft:../core/particle.fsh>
#undef main

#moj_import <createcraftedbeginning:beam_depth.glsl>

void main() {
    if (behindBeam()) {
        discard;
    }
    vanillaParticle();
}

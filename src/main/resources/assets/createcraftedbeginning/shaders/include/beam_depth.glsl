uniform sampler2D BeamDepth;

bool behindBeam() {
    return texelFetch(BeamDepth, ivec2(gl_FragCoord.xy), 0).g > gl_FragCoord.w;
}

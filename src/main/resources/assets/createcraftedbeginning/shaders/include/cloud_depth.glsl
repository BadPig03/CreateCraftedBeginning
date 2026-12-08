uniform sampler2D CloudDepth;
uniform int CloudForeground;

bool behindCloud() {
    return CloudForeground != 0 && gl_FragCoord.z >= texelFetch(CloudDepth, ivec2(gl_FragCoord.xy), 0).r;
}

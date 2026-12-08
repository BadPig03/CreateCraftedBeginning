#version 150

in float opacity;
in float fog;
out vec4 fragColor;

void main() {
    fragColor = vec4(1.0, 254.0 / 255.0, 244.0 / 255.0, opacity) * fog;
}

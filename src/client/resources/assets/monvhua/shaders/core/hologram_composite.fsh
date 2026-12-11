#version 150

#moj_import <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;
in vec2 texCoord0;
in vec4 vertexColor;
out vec4 fragColor;

void main() {
    float radius = length(texCoord0 * 2.0 - 1.0);
    float coverage = 1.0 - smoothstep(vertexColor.a, 1.0, radius);
    vec4 color = texture(Sampler0, texCoord0) * coverage;
    if (color.a <= 0.0) {
        discard;
    }
    fragColor = color * ColorModulator;
}

#version 150

// The world as seen from behind the other portal, drawn into a screen-sized framebuffer:
// sample it at this pixel's own screen position so the portal looks like a hole straight through.
uniform sampler2D Sampler0;
uniform vec2 ScreenSize;

out vec4 fragColor;

void main() {
    fragColor = vec4(texture(Sampler0, gl_FragCoord.xy / ScreenSize).rgb, 1.0);
}

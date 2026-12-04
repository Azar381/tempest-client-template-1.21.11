#version 330

uniform sampler2D InSampler;

layout(std140) uniform MotionBlur {
    mat4 Delta;   // turns a view direction of this frame into one of the previous frame
    vec4 Params;  // tan(half fov) x, y, shutter scale, longest blur in screen units
    vec4 Extra;   // forward (radial) amount, keep-centre-sharp 0/1, sample count, unused
};

in vec2 texCoord;
out vec4 fragColor;

// interleaved gradient noise: offsets the samples per pixel so they do not show as bands
float noise(vec2 p) {
    return fract(52.9829189 * fract(dot(p, vec2(0.06711056, 0.00583715))));
}

void main() {
    // where was the thing seen at this pixel on screen one frame ago?
    vec3 dir = mat3(Delta) * vec3((texCoord * 2.0 - 1.0) * Params.xy, -1.0);
    vec2 previous = dir.xy / (-dir.z * Params.xy) * 0.5 + 0.5;
    vec2 velocity = (texCoord - previous) * Params.z + (texCoord - 0.5) * Extra.x;
    // third person: your own character stays mid-screen while the camera turns, so leave it sharp
    velocity *= mix(1.0, smoothstep(0.10, 0.40, distance(texCoord, vec2(0.5))), Extra.y);

    float len = length(velocity);
    if (len > Params.w) {
        velocity *= Params.w / len;
    }

    int samples = int(Extra.z);
    float jitter = noise(gl_FragCoord.xy) - 0.5;
    vec3 sum = vec3(0.0);
    for (int i = 0; i < samples; i++) {
        float t = (float(i) + 0.5 + jitter * 0.8) / float(samples) - 0.5;
        sum += texture(InSampler, clamp(texCoord + velocity * t, vec2(0.0), vec2(1.0))).rgb;
    }
    // an average, never a sum: the picture cannot get brighter, and no earlier frame is reused
    fragColor = vec4(sum / float(samples), 1.0);
}

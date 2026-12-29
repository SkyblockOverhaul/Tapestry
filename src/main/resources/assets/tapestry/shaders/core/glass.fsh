#version 330
#extension GL_ARB_separate_shader_objects : enable

// The vertex shader is weaveui:core/rounded_image. From 26.3 on Minecraft links both by location.
#ifdef LOCATED
#define AT(n) layout(location = n)
#else
#define AT(n)
#endif

uniform sampler2D Sampler0;

AT(0) in vec4 vertexColor;    // white: the pane, black: its shine
AT(1) in vec2 texCoord0;
AT(2) in vec2 localPos;       // GUI px from the middle
AT(3) flat in vec2 halfSize;
AT(4) flat in vec4 radii;     // top-left, top-right, bottom-right, bottom-left

AT(0) out vec4 fragColor;

const float BEVEL = 9.0;
const float BEND = 11.0;
const vec2 LIGHT = vec2(-0.55, -0.835);

float roundedBox(vec2 p, vec2 b, vec4 r) {
    float rad = p.x < 0.0 ? (p.y < 0.0 ? r.x : r.w) : (p.y < 0.0 ? r.y : r.z);
    vec2 q = abs(p) - b + rad;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - rad;
}

vec2 outward(vec2 p) {
    // A softer shape than the box, so the normal turns smoothly inside of a corner.
    vec4 soft = min(max(radii, vec4(BEVEL)), vec4(min(halfSize.x, halfSize.y)));
    vec2 e = vec2(0.25, 0.0);
    vec2 g = vec2(roundedBox(p + e.xy, halfSize, soft) - roundedBox(p - e.xy, halfSize, soft),
                  roundedBox(p + e.yx, halfSize, soft) - roundedBox(p - e.yx, halfSize, soft));
    return g / max(length(g), 0.0001);
}

void main() {
    float d = roundedBox(localPos, halfSize, radii);
    float coverage = clamp(0.5 - d / max(fwidth(d), 0.0001), 0.0, 1.0) * vertexColor.a;
    // Texture steps for one GUI pixel. The derivatives come before any branch.
    vec2 perPixel = vec2(dFdx(texCoord0.x) / dFdx(localPos.x), dFdy(texCoord0.y) / dFdy(localPos.y));
    if (coverage <= 0.0) {
        discard;
    }
    float depth = max(-d, 0.0);
    float bevel = min(BEVEL, min(halfSize.x, halfSize.y) * 0.7);
    float rise = clamp(1.0 - depth / bevel, 0.0, 1.0);
    vec2 normal = outward(localPos);

    if (vertexColor.r > 0.5) {
        // A round edge bends the light more the closer it is to the border.
        float bend = (1.0 - sqrt(1.0 - rise * rise)) * BEND * bevel / BEVEL;
        vec2 shift = -normal * bend * perPixel;
        vec3 color = vec3(textureLod(Sampler0, texCoord0 + shift * 0.88, 0.0).r,
                          textureLod(Sampler0, texCoord0 + shift, 0.0).g,
                          textureLod(Sampler0, texCoord0 + shift * 1.12, 0.0).b);
        float gray = dot(color, vec3(0.2126, 0.7152, 0.0722));
        color = mix(vec3(gray), color, 1.35);
        color = mix(color, vec3(1.0), 0.05 + 0.07 * rise * rise);
        fragColor = vec4(clamp(color, 0.0, 1.0), coverage);
        return;
    }

    float facing = dot(normal, LIGHT);
    float glint = pow(max(facing, 0.0), 2.0) + 0.55 * pow(max(-facing, 0.0), 2.0);
    float line = 1.0 - smoothstep(0.35, 1.15, depth);
    float shine = line * (0.22 + 0.7 * glint) + rise * rise * rise * 0.16 * (0.4 + glint);
    shine += 0.06 * clamp(-localPos.y / halfSize.y, 0.0, 1.0);
    fragColor = vec4(1.0, 1.0, 1.0, clamp(shine, 0.0, 1.0) * coverage);
}

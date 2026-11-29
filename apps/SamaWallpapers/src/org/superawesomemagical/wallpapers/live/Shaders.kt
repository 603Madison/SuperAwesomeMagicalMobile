/*
 * Copyright (C) 2026 SuperAwesomeMagicalMobile
 * SPDX-License-Identifier: Apache-2.0
 */

package org.superawesomemagical.wallpapers.live

/** The live wallpapers' fragment shaders (GLSL ES 1.00). All drawn from scratch: no images. */
object Shaders {
    /** Uniforms, value noise and fbm, shared by every scene. */
    private const val COMMON = """
        #ifdef GL_FRAGMENT_PRECISION_HIGH
        precision highp float;
        #else
        precision mediump float;
        #endif
        uniform vec2 uRes;
        uniform float uTime;
        uniform float uReveal;
        uniform float uBloom;
        uniform float uScale;
        uniform float uOffset;
        uniform vec3 uTouch;

        float sq(float x) { return x * x; }
        float hash(vec2 p) {
            p = fract(p * vec2(123.34, 456.21));
            p += dot(p, p + 45.32);
            return fract(p.x * p.y);
        }
        float noise(vec2 p) {
            vec2 i = floor(p);
            vec2 f = fract(p);
            vec2 u = f * f * (3.0 - 2.0 * f);
            return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), u.x),
                       mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), u.x), u.y);
        }
        float fbm(vec2 p) {
            float v = 0.0;
            float a = 0.5;
            for (int i = 0; i < 5; i++) {
                v += a * noise(p);
                p = p * 2.03 + vec2(17.1, 9.2);
                a *= 0.5;
            }
            return v;
        }
        // Screen position, zoomed by the unlock animation; y up, 0..1.
        vec2 screenUv() {
            vec2 uv = gl_FragCoord.xy / uRes;
            return (uv - 0.5) / uScale + 0.5;
        }
        // Gentle fade in on waking, a soft vignette, and a little grain against banding.
        vec3 finish(vec3 col, vec2 uv) {
            col *= mix(0.15, 1.0, uReveal);
            float vig = smoothstep(1.25, 0.35, length((uv - 0.5) * vec2(1.0, 1.35)));
            col *= mix(0.82, 1.0, vig);
            col += (hash(gl_FragCoord.xy) - 0.5) * 0.012;
            return col;
        }
    """

    /**
     * Aurora over the mountains, inspired by the owner's picture of Vestrahorn: green, teal and
     * violet aurora curtains over a starry sky, a dark jagged massif with mist at its foot, a
     * cloud bank on the left, a pink glow on the horizon, and wet sand that mirrors it all.
     */
    const val AURORA_MOUNTAINS = COMMON + """
        const float HORIZON = 0.34;

        vec3 sky(vec2 p) {
            float h = clamp((p.y - HORIZON) / (1.0 - HORIZON), 0.0, 1.0);
            vec3 c = mix(vec3(0.42, 0.30, 0.70), vec3(0.17, 0.15, 0.50), smoothstep(0.0, 0.30, h));
            c = mix(c, vec3(0.05, 0.07, 0.26), smoothstep(0.30, 1.0, h));
            // Afterglow: pink, low on the right.
            float glow = exp(-sq((p.y - HORIZON - 0.05) * 11.0)) * smoothstep(-0.05, 0.25, p.x);
            c += vec3(0.62, 0.24, 0.48) * glow * 0.6;
            // Stars, twinkling slowly, fewer near the horizon.
            vec2 sp = p * 240.0;
            vec2 cell = floor(sp);
            float r = hash(cell);
            float star = step(0.984, r) * smoothstep(0.34, 0.0, length(fract(sp) - 0.5));
            float twinkle = 0.55 + 0.45 * sin(uTime * (0.6 + r * 2.0) + r * 40.0);
            c += vec3(0.92, 0.94, 1.0) * star * twinkle * smoothstep(0.1, 0.35, h);
            return c;
        }

        // Curtains of light: a wavy foot, rays rising from it, green low, violet high.
        vec3 aurora(vec2 p, float boost) {
            vec3 acc = vec3(0.0);
            for (int i = 0; i < 3; i++) {
                float fi = float(i);
                float x = p.x * (2.2 + 0.7 * fi) + fi * 4.1;
                float foot = 0.50 + 0.10 * fi + 0.05 * sin(x * 2.0 + uTime * 0.04 + fi * 1.3)
                    + 0.07 * (fbm(vec2(x * 1.1, uTime * (0.010 + 0.006 * fi))) - 0.5);
                float above = p.y - foot;
                float rays = fbm(vec2(x * 11.0 + uTime * 0.02, p.y * 0.4 - uTime * 0.012));
                rays = 0.25 + rays * rays * 2.2;
                float body = smoothstep(-0.05, 0.04, above) * exp(-max(above, 0.0) * (2.4 + 0.8 * fi));
                float patch = smoothstep(0.38, 0.78, fbm(vec2(x * 0.6 - uTime * 0.015, fi * 5.0 + 1.0)));
                float k = clamp(above * 2.8, 0.0, 1.0);
                // Greener on the left, bluer to the right, violet high up (as in the photo).
                float green = 0.70 + 0.30 * smoothstep(0.2, -0.25, p.x);
                vec3 low = mix(vec3(0.12, 0.72, 0.78), vec3(0.24, 1.0, 0.46), green);
                vec3 col = mix(low, vec3(0.14, 0.58, 0.88), smoothstep(0.30, 0.70, k));
                col = mix(col, vec3(0.52, 0.30, 0.92), smoothstep(0.60, 1.0, k));
                acc += col * body * rays * patch * (0.80 - 0.22 * fi);
            }
            return acc * boost;
        }

        // A jagged massif: a few sharp peaks, broken up by noise.
        float tent(float x, float c, float h, float left, float right) {
            float d = x - c;
            return h - (d < 0.0 ? -d * left : d * right);
        }
        float ridge(float x) {
            // One massif: a broad base with the summits standing up from it.
            float m = tent(x, 0.02, 0.10, 0.35, 0.40);
            m = max(m, tent(x, -0.27, 0.10, 0.6, 0.9));
            m = max(m, tent(x, -0.15, 0.17, 0.9, 1.6));
            m = max(m, tent(x, -0.06, 0.15, 1.8, 1.1));
            m = max(m, tent(x, 0.04, 0.21, 1.1, 2.0));
            m = max(m, tent(x, 0.11, 0.17, 2.2, 1.2));
            m = max(m, tent(x, 0.20, 0.19, 1.3, 1.6));
            m = max(m, tent(x, 0.30, 0.11, 1.0, 0.6));
            // Crags: rough at every scale, sharpest near the summits.
            m += 0.045 * (fbm(vec2(x * 16.0, 3.1)) - 0.5);
            m += 0.020 * (fbm(vec2(x * 55.0, 5.7)) - 0.5);
            m -= 0.018 * abs(sin(x * 70.0 + fbm(vec2(x * 9.0, 1.0)) * 6.0));
            return max(m, 0.0);
        }

        vec3 mountain(vec2 p, float my, float m) {
            // By height above the beach, not per peak: no seams where two peaks meet.
            float up = clamp(my / 0.21, 0.0, 1.0);
            vec3 rock = mix(vec3(0.09, 0.07, 0.18), vec3(0.27, 0.22, 0.44), up * 0.85);
            // Gullies and ridges in the rock face.
            rock *= 0.70 + 0.55 * fbm(vec2(p.x * 40.0 + p.y * 12.0, p.y * 22.0));
            // Faint aurora light on the upper slopes.
            rock += vec3(0.05, 0.12, 0.10) * smoothstep(0.6, 1.0, up);
            float mist = smoothstep(0.04, 0.0, my);
            return mix(rock, vec3(0.55, 0.50, 0.78), mist * 0.65);
        }

        vec3 scene(vec2 p, float boost) {
            // Bright curtains outshine the sky behind them instead of adding to its blue.
            vec3 light = aurora(p, boost);
            float strength = clamp(dot(light, vec3(0.4, 0.4, 0.2)) * 1.2, 0.0, 0.75);
            vec3 col = sky(p) * (1.0 - strength) + light;
            // A soft cloud bank on the left, just above the mountains.
            float cloud = fbm(vec2(p.x * 4.5 + uTime * 0.004, p.y * 9.0 + fbm(p * 6.0)));
            float band = exp(-sq((p.y - HORIZON - 0.13) * 8.0)) * smoothstep(0.08, -0.22, p.x);
            col = mix(col, vec3(0.82, 0.77, 0.94), clamp(band * smoothstep(0.48, 0.80, cloud) * 0.95, 0.0, 0.8));
            float m = ridge(p.x);
            float my = p.y - HORIZON;
            if (my < m) col = mountain(p, my, m);
            return col;
        }

        void main() {
            vec2 uv = screenUv();
            float aspect = uRes.x / uRes.y;
            vec2 p = vec2((uv.x - 0.5) * aspect + (uOffset - 0.5) * 0.06, uv.y);
            float boost = 1.0 + 0.8 * uBloom;
            vec3 col;
            if (p.y >= HORIZON) {
                col = scene(p, boost);
            } else {
                // Wet sand mirrors the scene; gentle ripples break it up.
                float d = HORIZON - p.y;
                float ripple = 0.0016 * sin(p.y * 300.0 + uTime * 0.9) * smoothstep(0.0, 0.06, d)
                    * (0.6 + 0.4 * fbm(vec2(p.x * 8.0, p.y * 30.0)));
                vec2 q = vec2(p.x + ripple, HORIZON + d);
                vec3 refl = scene(q, boost) * vec3(0.80, 0.80, 0.92);
                float wet = smoothstep(0.30, 0.55, fbm(vec2(p.x * 2.2, p.y * 4.0 + 3.0)));
                vec3 sand = vec3(0.17, 0.14, 0.27) + 0.03 * (fbm(vec2(p.x * 30.0, p.y * 70.0)) - 0.5);
                col = mix(sand, refl, 0.45 + 0.50 * wet);
                // A pale line of water at the shore.
                col += vec3(0.40, 0.38, 0.60) * exp(-sq(d * 90.0)) * 0.25;
            }
            gl_FragColor = vec4(finish(col, uv), 1.0);
        }
    """

    /** Aurora ribbons: SAM purple, green and blue light flowing slowly over slate. */
    const val AURORA_RIBBONS = COMMON + """
        void main() {
            vec2 uv = screenUv();
            float aspect = uRes.x / uRes.y;
            vec2 p = vec2((uv.x - 0.5) * aspect + (uOffset - 0.5) * 0.05, uv.y);
            float t = uTime;
            vec3 col = mix(vec3(0.075, 0.114, 0.188), vec3(0.043, 0.071, 0.125), uv.y);
            vec3 colours[3];
            colours[0] = vec3(0.55, 0.36, 0.96);   // purple
            colours[1] = vec3(0.21, 0.83, 0.60);   // green
            colours[2] = vec3(0.23, 0.51, 0.96);   // blue
            for (int i = 0; i < 3; i++) {
                float fi = float(i);
                float yc = 0.33 + 0.18 * fi + 0.07 * sin(p.x * 3.0 + t * 0.22 + fi * 2.0)
                    + 0.035 * sin(p.x * 7.0 - t * 0.15 + fi);
                float w = 0.045 + 0.015 * sin(t * 0.2 + fi * 1.7);
                float dist = p.y - yc;
                float glow = exp(-dist * dist / (w * w));
                float streaks = 0.55 + 0.45 * fbm(vec2(p.x * 26.0 + t * 0.08 + fi * 9.0, p.y * 3.0));
                float haze = exp(-dist * dist / (w * w * 12.0)) * 0.25;
                col += colours[i] * (glow * streaks + haze) * (0.8 + 0.6 * uBloom);
            }
            gl_FragColor = vec4(finish(col, uv), 1.0);
        }
    """

    /** SAM orbs, drifting: the orbs wallpaper's soft glows moving very slowly. */
    const val ORBS_DRIFT = COMMON + """
        void main() {
            vec2 uv = screenUv();
            float aspect = uRes.x / uRes.y;
            vec2 p = vec2(uv.x + (uOffset - 0.5) * 0.04, uv.y);
            vec3 col = mix(vec3(0.043, 0.071, 0.125), vec3(0.078, 0.059, 0.165), uv.y);
            vec3 colours[5];
            colours[0] = vec3(0.357, 0.247, 0.820);
            colours[1] = vec3(0.043, 0.478, 0.310);
            colours[2] = vec3(0.482, 0.310, 0.878);
            colours[3] = vec3(0.145, 0.388, 0.922);
            colours[4] = vec3(0.071, 0.639, 0.416);
            vec2 base[5];
            base[0] = vec2(0.18, 0.84); base[1] = vec2(0.86, 0.66); base[2] = vec2(0.30, 0.42);
            base[3] = vec2(0.78, 0.20); base[4] = vec2(0.40, 0.05);
            for (int i = 0; i < 5; i++) {
                float fi = float(i);
                vec2 c = base[i] + 0.09 * vec2(sin(uTime * 0.045 * (fi + 1.0) + fi),
                                               cos(uTime * 0.037 * (fi + 2.0) + fi * 2.0));
                vec2 d = (p - c) * vec2(1.0, 1.0 / aspect);
                float r = 0.8 + 0.1 * sin(uTime * 0.05 + fi);
                float a = 0.70 * exp(-2.2 * dot(d, d) / (r * r)) * (1.0 + 0.4 * uBloom);
                col = col * (1.0 - a) + colours[i] * a;
            }
            gl_FragColor = vec4(finish(col, uv), 1.0);
        }
    """

    /**
     * Fluid: coloured ink swirling slowly in the Aurora colours (warped noise). A touch on the
     * home screen stirs it where your finger is.
     */
    const val FLUID = COMMON + """
        void main() {
            vec2 uv = screenUv();
            float aspect = uRes.x / uRes.y;
            vec2 p = vec2(uv.x * aspect + (uOffset - 0.5) * 0.1, uv.y) * 1.4;
            float t = uTime * 0.03;
            if (uTouch.x >= 0.0) {
                vec2 tp = vec2(uTouch.x * aspect, uTouch.y) * 1.4;
                vec2 d = p - tp;
                float s = 2.2 * exp(-dot(d, d) * 5.0) * exp(-uTouch.z * 0.7);
                float cs = cos(s);
                float sn = sin(s);
                p = tp + vec2(cs * d.x - sn * d.y, sn * d.x + cs * d.y);
            }
            vec2 q = vec2(fbm(p + vec2(0.0, t)), fbm(p + vec2(5.2, 1.3) - t));
            vec2 r = vec2(fbm(p + 4.0 * q + vec2(1.7, 9.2) + 0.15 * t),
                          fbm(p + 4.0 * q + vec2(8.3, 2.8) - 0.126 * t));
            float f = fbm(p + 4.0 * r);
            // Colour cycles purple -> green -> blue -> purple along the flow, so the mix stays
            // balanced however the fields drift; depth (f) sets how bright or shadowed it is.
            float h = fract(q.x * 2.5 + r.y * 2.0 + f * 1.5);
            vec3 purple = vec3(0.42, 0.29, 0.88);
            vec3 green = vec3(0.10, 0.72, 0.46);
            vec3 blue = vec3(0.17, 0.43, 0.96);
            vec3 hue = h < 1.0 / 3.0 ? mix(purple, green, smoothstep(0.0, 1.0, h * 3.0))
                : h < 2.0 / 3.0 ? mix(green, blue, smoothstep(0.0, 1.0, h * 3.0 - 1.0))
                : mix(blue, purple, smoothstep(0.0, 1.0, h * 3.0 - 2.0));
            vec3 col = mix(vec3(0.04, 0.06, 0.12), hue, smoothstep(0.18, 0.62, f));
            col *= 0.75 + 0.5 * f + 0.4 * uBloom;
            gl_FragColor = vec4(finish(col, uv), 1.0);
        }
    """
}

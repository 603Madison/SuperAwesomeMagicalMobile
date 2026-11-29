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
     * Aurora over the mountains, inspired by the owner's picture of Vestrahorn: a starry sky with
     * green-to-violet aurora curtains, a jagged ridge with mist at its foot, a pink glow on the
     * horizon, and wet sand that mirrors it all.
     */
    const val AURORA_MOUNTAINS = COMMON + """
        const float HORIZON = 0.36;

        vec3 sky(vec2 p) {
            float h = clamp((p.y - HORIZON) / (1.0 - HORIZON), 0.0, 1.0);
            vec3 c = mix(vec3(0.46, 0.33, 0.72), vec3(0.16, 0.14, 0.46), smoothstep(0.0, 0.35, h));
            c = mix(c, vec3(0.035, 0.055, 0.21), smoothstep(0.35, 1.0, h));
            // Afterglow, pink, low on the right.
            float glow = exp(-sq((p.y - HORIZON - 0.035) * 13.0)) * smoothstep(-0.1, 0.3, p.x);
            c += vec3(0.55, 0.22, 0.42) * glow * 0.55;
            // Stars, twinkling slowly, fewer near the horizon.
            vec2 sp = p * 230.0;
            vec2 cell = floor(sp);
            float r = hash(cell);
            float star = step(0.986, r) * smoothstep(0.32, 0.0, length(fract(sp) - 0.5));
            float twinkle = 0.55 + 0.45 * sin(uTime * (0.6 + r * 2.0) + r * 40.0);
            c += vec3(0.92, 0.94, 1.0) * star * twinkle * smoothstep(0.05, 0.3, h);
            return c;
        }

        vec3 aurora(vec2 p, float boost) {
            vec3 acc = vec3(0.0);
            for (int i = 0; i < 3; i++) {
                float fi = float(i);
                float x = p.x * (1.5 + 0.5 * fi) + fi * 3.7;
                float foot = 0.57 + 0.09 * fi + 0.05 * sin(x * 2.2 + uTime * 0.05 + fi)
                    + 0.06 * (fbm(vec2(x * 1.2, uTime * (0.012 + 0.008 * fi))) - 0.5);
                float above = p.y - foot;
                float rays = fbm(vec2(x * 9.0 + uTime * 0.025, p.y * 0.5 - uTime * 0.015));
                rays = rays * rays * 2.4;
                float body = smoothstep(-0.02, 0.025, above) * exp(-max(above, 0.0) * (2.6 + fi));
                float patch = smoothstep(0.32, 0.72, fbm(vec2(x * 0.8 - uTime * 0.018, fi * 5.0)));
                float k = clamp(above * 3.5, 0.0, 1.0);
                vec3 col = mix(vec3(0.24, 0.95, 0.62), vec3(0.16, 0.70, 0.86), smoothstep(0.0, 0.4, k));
                col = mix(col, vec3(0.56, 0.36, 0.96), smoothstep(0.35, 1.0, k));
                acc += col * body * rays * patch * (0.95 - 0.2 * fi);
            }
            return acc * boost;
        }

        // The ridge's height above the horizon: a massif in the middle with jagged peaks.
        float ridge(float x) {
            float env = exp(-sq(x * 1.7));
            float m = 0.15 * env;
            m += 0.07 * env * (fbm(vec2(x * 5.5, 1.3)) - 0.35);
            m += 0.045 * env * abs(sin(x * 17.0 + 1.0)) * fbm(vec2(x * 13.0, 4.1));
            m += 0.012 * (1.0 - env) * fbm(vec2(x * 4.0, 7.7));
            return max(m, 0.0);
        }

        vec3 mountain(vec2 p, float my, float m) {
            float shade = my / max(m, 0.001);
            vec3 rock = mix(vec3(0.16, 0.12, 0.29), vec3(0.37, 0.31, 0.57), shade * 0.75);
            rock += 0.06 * (fbm(vec2(p.x * 38.0, p.y * 38.0)) - 0.5);
            float mist = smoothstep(0.055, 0.0, my);
            return mix(rock, vec3(0.63, 0.57, 0.84), mist * 0.8);
        }

        void main() {
            vec2 uv = screenUv();
            float aspect = uRes.x / uRes.y;
            vec2 p = vec2((uv.x - 0.5) * aspect + (uOffset - 0.5) * 0.06, uv.y);
            float boost = 1.0 + 0.8 * uBloom;
            vec3 col;
            if (p.y >= HORIZON) {
                col = sky(p) + aurora(p, boost);
                // A soft cloud bank on the left, near the mountain.
                float cloud = fbm(vec2(p.x * 3.0 + uTime * 0.004, p.y * 8.0));
                float band = exp(-sq((p.y - HORIZON - 0.10) * 8.5)) * smoothstep(0.12, -0.28, p.x);
                col = mix(col, vec3(0.81, 0.75, 0.93), clamp(band * smoothstep(0.42, 0.8, cloud), 0.0, 1.0) * 0.9);
                float m = ridge(p.x);
                float my = p.y - HORIZON;
                if (my < m) col = mountain(p, my, m);
            } else {
                // Wet sand mirrors the sky; ripples break the reflection up a little.
                float d = HORIZON - p.y;
                vec2 q = vec2(p.x + 0.004 * sin(p.y * 210.0 + uTime * 1.1) * smoothstep(0.0, 0.1, d),
                              HORIZON + d * 0.9);
                vec3 refl = sky(q) + aurora(q, boost);
                float m = ridge(q.x);
                float my = q.y - HORIZON;
                if (my < m) refl = mountain(q, my, m) * 0.85;
                float wet = smoothstep(0.38, 0.62, fbm(vec2(p.x * 2.4, p.y * 5.0 + 3.0)));
                vec3 sand = vec3(0.20, 0.17, 0.32) + 0.05 * (fbm(vec2(p.x * 30.0, p.y * 70.0)) - 0.5);
                col = mix(sand, refl * 0.78, 0.30 + 0.62 * wet);
                // Foam at the water's edge on the right.
                float shore = exp(-sq((p.y - HORIZON + 0.025 + 0.01 * sin(p.x * 8.0 + uTime * 0.3)) * 60.0));
                col += vec3(0.55, 0.52, 0.72) * shore * smoothstep(0.05, 0.3, p.x) * 0.35;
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
            vec2 p = vec2(uv.x * aspect + (uOffset - 0.5) * 0.1, uv.y) * 2.2;
            float t = uTime * 0.035;
            if (uTouch.x >= 0.0) {
                vec2 tp = vec2(uTouch.x * aspect, uTouch.y) * 2.2;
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
            vec3 col = mix(vec3(0.05, 0.07, 0.13), vec3(0.36, 0.25, 0.82), clamp(f * f * 2.2, 0.0, 1.0));
            col = mix(col, vec3(0.06, 0.55, 0.36), clamp(length(q) - 0.2, 0.0, 1.0) * 0.65);
            col = mix(col, vec3(0.15, 0.40, 0.93), clamp(r.x, 0.0, 1.0) * 0.45);
            col *= (f * f * f + 0.6 * f * f + 0.5 * f) * (1.7 + 0.5 * uBloom);
            gl_FragColor = vec4(finish(col, uv), 1.0);
        }
    """
}

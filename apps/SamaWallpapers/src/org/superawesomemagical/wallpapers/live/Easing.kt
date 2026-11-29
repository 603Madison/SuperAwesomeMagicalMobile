/*
 * Copyright (C) 2026 SuperAwesomeMagicalMobile
 * SPDX-License-Identifier: Apache-2.0
 */

package org.superawesomemagical.wallpapers.live

/** SuperAwesomeMagicalLinux's motion curves (D67), as CSS-style cubic beziers. */
object Easing {
    /** Gentle overshoot that settles: Linux's DefaultSpatial, cubic-bezier(0.38, 1.21, 0.22, 1). */
    fun samaSpatial(t: Float) = cubicBezier(0.38f, 1.21f, 0.22f, 1f, t)

    /** Linux's Standard: cubic-bezier(0.2, 0, 0, 1), no overshoot. */
    fun standard(t: Float) = cubicBezier(0.2f, 0f, 0f, 1f, t)

    /** y for a given x on the curve from (0,0) to (1,1) with control points (x1,y1), (x2,y2). */
    fun cubicBezier(x1: Float, y1: Float, x2: Float, y2: Float, x: Float): Float {
        if (x <= 0f) return 0f
        if (x >= 1f) return 1f
        fun bez(a: Float, b: Float, t: Float): Float {
            val u = 1f - t
            return 3f * u * u * t * a + 3f * u * t * t * b + t * t * t
        }
        // Solve x(t) = x by bisection: plenty precise for animation, and can't diverge.
        var lo = 0f
        var hi = 1f
        var t = x
        repeat(24) {
            t = (lo + hi) / 2f
            if (bez(x1, x2, t) < x) lo = t else hi = t
        }
        return bez(y1, y2, t)
    }
}

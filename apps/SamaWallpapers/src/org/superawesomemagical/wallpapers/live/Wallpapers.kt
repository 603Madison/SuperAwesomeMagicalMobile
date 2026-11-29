/*
 * Copyright (C) 2026 SuperAwesomeMagicalMobile
 * SPDX-License-Identifier: Apache-2.0
 */

package org.superawesomemagical.wallpapers.live

/** Aurora over the mountains (inspired by Vestrahorn): the richest scene, so a calmer frame rate. */
class AuroraMountainsWallpaper : ShaderWallpaperService() {
    override val fragmentShader = Shaders.AURORA_MOUNTAINS
    override val framesPerSecond = 24
}

/** Aurora ribbons in SAM purple, green and blue. */
class AuroraRibbonsWallpaper : ShaderWallpaperService() {
    override val fragmentShader = Shaders.AURORA_RIBBONS
}

/** The SAM orbs, drifting. Nothing fine to see, so a quarter of the resolution is plenty. */
class OrbsDriftWallpaper : ShaderWallpaperService() {
    override val fragmentShader = Shaders.ORBS_DRIFT
    override val renderScale = 0.35f
    override val framesPerSecond = 20
}

/** Coloured fluid that swirls where you touch. */
class FluidWallpaper : ShaderWallpaperService() {
    override val fragmentShader = Shaders.FLUID
    override val reactsToTouch = true
}

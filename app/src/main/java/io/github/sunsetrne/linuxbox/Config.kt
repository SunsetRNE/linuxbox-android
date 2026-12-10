package io.github.sunsetrne.linuxbox

import android.content.Context

/**
 * Build-time configuration. The manifest URL points at the GitHub Release asset
 * published by .github/workflows/image.yml.
 */
object Config {
    const val REPO = "SunsetRNE/linuxbox-android"
    const val MANIFEST_URL =
        "https://github.com/$REPO/releases/latest/download/manifest.json"

    fun paths(context: Context) = io.github.sunsetrne.linuxbox.sandbox.SandboxPaths(context)
}

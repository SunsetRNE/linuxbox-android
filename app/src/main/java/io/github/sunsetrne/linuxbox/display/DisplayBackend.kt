package io.github.sunsetrne.linuxbox.display

import android.content.Context
import android.view.View

/**
 * Display backends are pluggable so the MIT app can stay MIT.
 *
 * v1  : VncDisplayBackend  - Xvfb + x11vnc in the guest, noVNC inside a WebView.
 * v2  : a GPL-3.0 plugin APK running its own process with a GLES-backed X server,
 *       bound through the same interface. Never link GPL code into this app.
 */
interface DisplayBackend {
    val id: String
    val supportsHardwareAcceleration: Boolean

    fun createView(context: Context): View
    fun start()
    fun stop()
}

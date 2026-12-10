package io.github.sunsetrne.linuxbox.sandbox

import android.content.Context
import java.io.File

/**
 * Everything the sandbox owns lives under the app's private files directory.
 * It must never live on /sdcard: FUSE adds a per-syscall penalty on top of proot's.
 */
class SandboxPaths(context: Context) {

    val base: File = File(context.filesDir, "sandbox")
    val rootfsRoot: File = File(base, "rootfs")
    val versions: File = File(rootfsRoot, "versions")
    val current: File = File(rootfsRoot, "current")
    val home: File = File(base, "home")
    val projects: File = File(base, "projects")
    val downloads: File = File(context.cacheDir, "downloads")

    fun ensure() {
        listOf(base, rootfsRoot, versions, home, projects, downloads).forEach { it.mkdirs() }
    }

    fun versionDir(version: String): File = File(versions, version)

    fun installedVersion(): String? {
        val target = try {
            if (current.exists()) java.nio.file.Files.readSymbolicLink(current.toPath()).toString() else null
        } catch (_: Exception) {
            null
        }
        return target?.substringAfterLast('/')
    }
}

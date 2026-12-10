package io.github.sunsetrne.linuxbox.sandbox

import android.content.Context
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Starts the guest through the standalone proot executable.
 *
 * proot is exec'd as a separate process (never dlopen'd). That is what keeps the
 * app MIT: the GPL-2.0 binary stays a separate program talking to us through argv,
 * pipes and exit codes.
 */
object ProotLauncher {

    private const val BIN_NAME = "libproot.so" // executables must live in the native lib dir

    fun binary(context: Context): File = File(context.applicationInfo.nativeLibraryDir, BIN_NAME)

    fun isAvailable(context: Context): Boolean = binary(context).canExecute()

    fun command(
        context: Context,
        paths: SandboxPaths,
        guestCommand: List<String>,
    ): List<String> = buildList {
        add(binary(context).absolutePath)
        add("--link2symlink")
        add("-0")                                  // fake root inside the guest
        add("-r"); add(paths.current.absolutePath) // guest rootfs
        add("-b"); add("/dev")
        add("-b"); add("/proc")
        add("-b"); add("/sys")
        add("-b"); add("${paths.home.absolutePath}:/root")
        add("-b"); add("${paths.projects.absolutePath}:/workspace")
        add("-b"); add("/storage/emulated/0:/mnt/sdcard")
        add("-w"); add("/root")
        add("--kill-on-exit")
        addAll(guestCommand)
    }

    fun environment(context: Context, paths: SandboxPaths): Map<String, String> = mapOf(
        "HOME" to "/root",
        "USER" to "root",
        "TERM" to "xterm-256color",
        "LANG" to "C.UTF-8",
        "PATH" to "/root/.local/bin:/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin",
        "LD_LIBRARY_PATH" to context.applicationInfo.nativeLibraryDir,
        "PROOT_TMP_DIR" to paths.downloads.absolutePath,
        "PROOT_NO_SECCOMP" to "1",
    )

    fun start(
        context: Context,
        paths: SandboxPaths,
        guestCommand: List<String>,
    ): Process {
        val pb = ProcessBuilder(command(context, paths, guestCommand))
        pb.environment().putAll(environment(context, paths))
        pb.redirectErrorStream(true)
        return pb.start()
    }

    fun runAndCollect(
        context: Context,
        paths: SandboxPaths,
        guestCommand: List<String>,
        timeoutSeconds: Long = 60,
    ): String {
        val process = start(context, paths, guestCommand)
        val output = process.inputStream.bufferedReader().readText()
        process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
        return output
    }
}

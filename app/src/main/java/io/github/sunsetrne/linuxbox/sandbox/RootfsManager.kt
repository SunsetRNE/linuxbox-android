package io.github.sunsetrne.linuxbox.sandbox

import android.content.Context
import android.system.Os
import com.github.luben.zstd.ZstdInputStream
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Downloads and installs the full rootfs image.
 *
 * Layout: <files>/sandbox/rootfs/versions/<version>/ and a `current` symlink.
 * The previous version is kept so the updater can roll back.
 */
class RootfsManager(private val context: Context, private val paths: SandboxPaths) {

    fun install(manifest: ImageManifest, onProgress: (downloaded: Long, total: Long) -> Unit): File {
        paths.ensure()
        val archive = File(paths.downloads, "rootfs-${manifest.version}.tar.zst")

        if (!archive.exists() || archive.length() != manifest.sizeBytes) {
            download(manifest, archive, onProgress)
        }

        val digest = sha256(archive)
        require(digest.equals(manifest.sha256, ignoreCase = true)) {
            "checksum mismatch: expected ${manifest.sha256}, got $digest"
        }

        val target = paths.versionDir(manifest.version)
        if (target.exists()) target.deleteRecursively()
        target.mkdirs()
        extract(archive, target)

        // Atomic-ish switch: new symlink replaces the old one.
        val tmpLink = File(paths.rootfsRoot, "current.new")
        if (tmpLink.exists()) tmpLink.delete()
        Os.symlink(target.absolutePath, tmpLink.absolutePath)
        if (paths.current.exists()) paths.current.delete()
        Os.rename(tmpLink.absolutePath, paths.current.absolutePath)

        archive.delete()
        return target
    }

    /**
     * Walks every source, resuming where the previous attempt stopped.
     * Two attempts per source: a dropped connection is normal on mobile networks.
     */
    private fun download(manifest: ImageManifest, dest: File, onProgress: (Long, Long) -> Unit) {
        val sources = manifest.sources()
        require(sources.isNotEmpty()) { "manifest has no download sources" }
        var last: Throwable? = null
        for (source in sources) {
            repeat(2) {
                try {
                    fetch(source, manifest.sizeBytes, dest, onProgress)
                    return
                } catch (t: Throwable) {
                    last = t
                    // A full-size file with a bad checksum will never be fixed by resuming.
                    if (manifest.sizeBytes in 1..dest.length()) dest.delete()
                }
            }
        }
        throw IllegalStateException("all ${sources.size} source(s) failed: ${last?.message}", last)
    }

    private fun fetch(source: String, expected: Long, dest: File, onProgress: (Long, Long) -> Unit) {
        var existing = if (dest.exists()) dest.length() else 0L
        if (expected in 1..existing) {
            dest.delete()
            existing = 0
        }

        val conn = (URL(source).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 30_000
            if (existing > 0) setRequestProperty("Range", "bytes=$existing-")
        }
        try {
            conn.connect()
            if (conn.responseCode >= 400) error("HTTP ${conn.responseCode} from $source")
            val partial = conn.responseCode == HttpURLConnection.HTTP_PARTIAL
            var written = if (partial) existing else 0L
            conn.inputStream.use { input ->
                FileOutputStream(dest, partial).use { out ->
                    val buf = ByteArray(1 shl 20)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        written += n
                        onProgress(written, expected)
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(1 shl 20)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun extract(archive: File, target: File) {
        val stream: InputStream = ZstdInputStream(BufferedInputStream(archive.inputStream()))
        TarArchiveInputStream(stream).use { tar ->
            while (true) {
                val entry = tar.nextEntry ?: break
                val out = File(target, entry.name)
                val canonical = out.canonicalFile
                require(canonical.path.startsWith(target.canonicalPath + File.separator)) {
                    "unsafe path in archive: ${entry.name}"
                }
                when {
                    entry.isDirectory -> canonical.mkdirs()
                    entry.isSymbolicLink -> {
                        canonical.parentFile?.mkdirs()
                        if (canonical.exists()) canonical.delete()
                        Os.symlink(entry.linkName, canonical.absolutePath)
                    }
                    entry.isLink -> {
                        val src = File(target, entry.linkName)
                        canonical.parentFile?.mkdirs()
                        if (canonical.exists()) canonical.delete()
                        Os.link(src.absolutePath, canonical.absolutePath)
                    }
                    else -> {
                        canonical.parentFile?.mkdirs()
                        canonical.outputStream().use { outStream -> tar.copyTo(outStream) }
                        applyMode(canonical, entry.mode)
                    }
                }
            }
        }
    }

    private fun applyMode(file: File, mode: Int) {
        try {
            Os.chmod(file.absolutePath, mode and 0x1FF)
        } catch (_: Exception) {
            // non-fatal: modes matter for the guest, not for extraction correctness
        }
    }
}

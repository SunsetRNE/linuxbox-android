package io.github.sunsetrne.linuxbox.sandbox

import org.json.JSONObject

/**
 * Release manifest published next to the rootfs asset. Signed with minisign;
 * signature verification is wired in M3, checksum verification in M1.
 */
data class ImageManifest(
    val version: String,
    val url: String,
    val sha256: String,
    val sizeBytes: Long,
) {
    companion object {
        fun parse(json: String): ImageManifest {
            val o = JSONObject(json)
            return ImageManifest(
                version = o.getString("version"),
                url = o.getString("url"),
                sha256 = o.getString("sha256"),
                sizeBytes = o.optLong("size", 0L),
            )
        }
    }
}

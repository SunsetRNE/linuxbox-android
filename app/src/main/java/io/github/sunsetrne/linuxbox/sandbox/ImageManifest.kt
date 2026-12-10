package io.github.sunsetrne.linuxbox.sandbox

import org.json.JSONObject

/**
 * Release manifest published next to the rootfs asset.
 *
 * `mirrors` lists alternative download sources. Single-source downloads from
 * a phone network drop often (measured: 167 KB/s and a broken connection at
 * 75 MB), so the installer walks every source before giving up.
 */
data class ImageManifest(
    val version: String,
    val url: String,
    val sha256: String,
    val sizeBytes: Long,
    val mirrors: List<String> = emptyList(),
) {
    fun sources(): List<String> = buildList {
        add(url)
        addAll(mirrors)
    }.distinct()

    companion object {
        fun parse(json: String): ImageManifest {
            val o = JSONObject(json)
            val mirrors = o.optJSONArray("mirrors")?.let { arr ->
                (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
            } ?: emptyList()
            return ImageManifest(
                version = o.getString("version"),
                url = o.getString("url"),
                sha256 = o.getString("sha256"),
                sizeBytes = o.optLong("size", 0L),
                mirrors = mirrors,
            )
        }
    }
}

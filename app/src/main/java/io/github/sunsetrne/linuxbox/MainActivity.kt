package io.github.sunsetrne.linuxbox

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import io.github.sunsetrne.linuxbox.sandbox.ImageManifest
import io.github.sunsetrne.linuxbox.sandbox.ProotLauncher
import io.github.sunsetrne.linuxbox.sandbox.RootfsManager
import io.github.sunsetrne.linuxbox.sandbox.SandboxService
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private lateinit var status: TextView
    private lateinit var progress: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        status = findViewById(R.id.status)
        progress = findViewById(R.id.progress)

        findViewById<Button>(R.id.btn_terminal).setOnClickListener {
            startActivity(Intent(this, TerminalActivity::class.java))
        }

        findViewById<Button>(R.id.btn_install).setOnClickListener { installImage() }

        findViewById<Button>(R.id.btn_service).setOnClickListener {
            SandboxService.start(this)
            refresh()
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val paths = Config.paths(this)
        val version = paths.installedVersion() ?: getString(R.string.status_not_installed)
        val proot = if (ProotLauncher.isAvailable(this)) "ready" else "missing"
        status.text = getString(R.string.status_template, version, proot)
    }

    private fun installImage() {
        progress.text = getString(R.string.install_fetching)
        thread {
            try {
                val manifest = fetchManifest(Config.MANIFEST_URL)
                val manager = RootfsManager(applicationContext, Config.paths(applicationContext))
                var lastShown = 0L
                manager.install(manifest) { done, total ->
                    val mb = done / (1024 * 1024)
                    if (mb != lastShown) {
                        lastShown = mb
                        runOnUiThread {
                            progress.text = getString(
                                R.string.install_progress, mb, total / (1024 * 1024)
                            )
                        }
                    }
                }
                runOnUiThread {
                    progress.text = getString(R.string.install_done, manifest.version)
                    refresh()
                }
            } catch (t: Throwable) {
                runOnUiThread {
                    progress.text = getString(R.string.install_failed, t.message ?: t.javaClass.simpleName)
                }
            }
        }
    }

    private fun fetchManifest(url: String): ImageManifest {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 30_000
            instanceFollowRedirects = true
        }
        conn.connect()
        return conn.inputStream.bufferedReader().use { ImageManifest.parse(it.readText()) }
    }
}

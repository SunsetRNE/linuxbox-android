package io.github.sunsetrne.linuxbox

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import io.github.sunsetrne.linuxbox.sandbox.ProotLauncher
import io.github.sunsetrne.linuxbox.sandbox.SandboxService

class MainActivity : AppCompatActivity() {

    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        status = findViewById(R.id.status)

        findViewById<Button>(R.id.btn_terminal).setOnClickListener {
            startActivity(Intent(this, TerminalActivity::class.java))
        }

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
        val prootReady = if (ProotLauncher.isAvailable(this)) "ready" else "missing"
        status.text = getString(R.string.status_template, version, prootReady)
    }
}

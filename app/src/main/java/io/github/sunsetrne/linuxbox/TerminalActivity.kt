package io.github.sunsetrne.linuxbox

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import io.github.sunsetrne.linuxbox.sandbox.ProotLauncher
import kotlin.concurrent.thread

class TerminalActivity : AppCompatActivity() {

    private lateinit var output: TextView
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_terminal)
        output = findViewById(R.id.output)
        scroll = findViewById(R.id.scroll)
        input = findViewById(R.id.input)

        findViewById<Button>(R.id.run).setOnClickListener { run(input.text.toString()) }
    }

    private fun run(commandLine: String) {
        if (commandLine.isBlank()) return
        input.setText("")
        append("$ $commandLine\n")
        val paths = Config.paths(this)
        thread {
            try {
                val process = ProotLauncher.start(
                    this,
                    paths,
                    listOf("/bin/bash", "-lc", commandLine),
                )
                process.inputStream.bufferedReader().forEachLine { line ->
                    runOnUiThread { append("$line\n") }
                }
                val code = process.waitFor()
                runOnUiThread { append("[exit $code]\n") }
            } catch (t: Throwable) {
                runOnUiThread { append("[error] ${t.message}\n") }
            }
        }
    }

    private fun append(text: String) {
        output.append(text)
        scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
    }
}

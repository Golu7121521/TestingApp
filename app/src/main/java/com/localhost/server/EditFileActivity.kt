package com.localhost.server

import android.app.Activity
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.io.File

/** Simple text editor for a hosted file. */
class EditFileActivity : Activity() {

    private lateinit var file: File
    private lateinit var rel: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        rel = intent.getStringExtra("path") ?: run { finish(); return }
        val root = wwwDirOf(this).canonicalFile
        val target = File(root, rel).canonicalFile
        if (!target.path.startsWith(root.path + File.separator)) {
            Toast.makeText(this, "Invalid path", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        file = target
        if (!file.exists()) file.writeText("")

        val pad = dp(12)
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        container.addView(TextView(this).apply {
            text = rel
            textSize = 18f
            setTypeface(null, android.graphics.Typeface.BOLD)
        })

        container.addView(TextView(this).apply {
            text = "URL: http://localhost:${ServerState.port}/$rel"
            textSize = 13f
            setPadding(0, dp(4), 0, dp(8))
        })

        val editor = EditText(this).apply {
            typeface = android.graphics.Typeface.MONOSPACE
            gravity = Gravity.TOP or Gravity.START
            inputType = InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                    InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setText(file.readText())
        }
        container.addView(editor, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        container.addView(Button(this).apply {
            text = "Save"
            setOnClickListener {
                file.writeText(editor.text.toString())
                Toast.makeText(context, "Saved", Toast.LENGTH_SHORT).show()
            }
        })

        setContentView(container)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}

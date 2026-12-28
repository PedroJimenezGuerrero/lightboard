package dev.lightboard.ime

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout

/** A screen with two text fields, for the keyboard to type into during tests. */
class HostActivity : Activity() {
    lateinit var first: EditText
    lateinit var second: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        first = EditText(this).apply { id = 1 }
        second = EditText(this).apply { id = 2 }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.TOP
            addView(first)
            addView(second)
        })
    }
}

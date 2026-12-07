package com.darktone.cam

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#070707"))
            setPadding(48, 48, 48, 48)
        }

        root.addView(TextView(this).apply {
            text = "DarkTone Cam"
            textSize = 30f
            setTextColor(Color.parseColor("#D9CDB8"))
            gravity = Gravity.CENTER
        })

        root.addView(TextView(this).apply {
            text = "La compilación funciona.\n\n" +
                   "Android ${Build.VERSION.RELEASE} · SDK ${Build.VERSION.SDK_INT}\n" +
                   "${Build.MANUFACTURER} ${Build.MODEL}"
            textSize = 14f
            setTextColor(Color.parseColor("#8A8A8A"))
            gravity = Gravity.CENTER
            setPadding(0, 32, 0, 0)
        })

        setContentView(root)
    }
}

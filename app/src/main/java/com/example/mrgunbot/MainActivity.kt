package com.example.mrgunbot

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("mrgunbot", MODE_PRIVATE) }
    private lateinit var status: TextView
    private lateinit var armButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Never leave experimental auto-fire armed across a fresh app launch.
        prefs.edit().putBoolean("auto_fire_armed", false).apply()

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 32, 32, 32)
        }
        layout.addView(TextView(this).apply {
            text = "Mr Gun Bot — экспериментальный прототип\n\n" +
                "Сначала включи службу специальных возможностей. " +
                "Затем при необходимости отдельно включи экспериментальную автострельбу.\n\n" +
                "Важно: детектор белых областей ещё не проверен на устройстве и может ошибаться. " +
                "Не оставляй автострельбу включённой без наблюдения. " +
                "При каждом новом запуске приложения она автоматически выключается."
            textSize = 17f
        })
        layout.addView(Button(this).apply {
            text = "Открыть специальные возможности"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        })
        status = TextView(this).apply {
            textSize = 16f
            setPadding(0, 24, 0, 8)
        }
        layout.addView(status)
        armButton = Button(this).apply {
            setOnClickListener {
                val next = !prefs.getBoolean("auto_fire_armed", false)
                prefs.edit().putBoolean("auto_fire_armed", next).apply()
                refreshArmState()
            }
        }
        layout.addView(armButton)
        setContentView(layout)
        refreshArmState()
    }

    override fun onResume() {
        super.onResume()
        refreshArmState()
    }

    private fun refreshArmState() {
        val armed = prefs.getBoolean("auto_fire_armed", false)
        status.text = if (armed) {
            "Экспериментальная автострельба: ВКЛЮЧЕНА"
        } else {
            "Экспериментальная автострельба: выключена"
        }
        armButton.text = if (armed) {
            "ОСТАНОВИТЬ АВТОСТРЕЛЬБУ"
        } else {
            "ВКЛЮЧИТЬ ТЕСТ АВТОСТРЕЛЬБЫ"
        }
    }
}

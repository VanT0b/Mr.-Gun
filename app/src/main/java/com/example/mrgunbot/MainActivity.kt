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
    private lateinit var fireStatus: TextView
    private lateinit var restartStatus: TextView
    private lateinit var fireButton: Button
    private lateinit var restartButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Safety: automation is disarmed on every fresh app launch.
        prefs.edit()
            .putBoolean("auto_fire_armed", false)
            .putBoolean("auto_restart_armed", false)
            .apply()

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 32, 32, 32)
        }
        layout.addView(TextView(this).apply {
            text = "Mr Gun Bot — экспериментальный прототип\n\n" +
                "Включи службу специальных возможностей. Автострельба и автоперезапуск " +
                "управляются отдельно. Автоперезапуск ищет надпись RETRY / RESTART / " +
                "PLAY AGAIN / TRY AGAIN и нажимает по найденному тексту.\n\n" +
                "Распознавание экспериментальное: проверяй работу и не оставляй бота " +
                "без наблюдения. При каждом новом запуске обе функции выключаются."
            textSize = 17f
        })
        layout.addView(Button(this).apply {
            text = "Открыть специальные возможности"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        })

        fireStatus = TextView(this).apply {
            textSize = 16f
            setPadding(0, 24, 0, 8)
        }
        layout.addView(fireStatus)
        fireButton = Button(this).apply {
            setOnClickListener {
                val next = !prefs.getBoolean("auto_fire_armed", false)
                prefs.edit().putBoolean("auto_fire_armed", next).apply()
                refreshStates()
            }
        }
        layout.addView(fireButton)

        restartStatus = TextView(this).apply {
            textSize = 16f
            setPadding(0, 20, 0, 8)
        }
        layout.addView(restartStatus)
        restartButton = Button(this).apply {
            setOnClickListener {
                val next = !prefs.getBoolean("auto_restart_armed", false)
                prefs.edit().putBoolean("auto_restart_armed", next).apply()
                refreshStates()
            }
        }
        layout.addView(restartButton)

        setContentView(layout)
        refreshStates()
    }

    override fun onResume() {
        super.onResume()
        refreshStates()
    }

    private fun refreshStates() {
        val fireArmed = prefs.getBoolean("auto_fire_armed", false)
        fireStatus.text = if (fireArmed) {
            "Экспериментальная автострельба: ВКЛЮЧЕНА"
        } else {
            "Экспериментальная автострельба: выключена"
        }
        fireButton.text = if (fireArmed) {
            "ОСТАНОВИТЬ АВТОСТРЕЛЬБУ"
        } else {
            "ВКЛЮЧИТЬ ТЕСТ АВТОСТРЕЛЬБЫ"
        }

        val restartArmed = prefs.getBoolean("auto_restart_armed", false)
        restartStatus.text = if (restartArmed) {
            "Автоперезапуск: ВКЛЮЧЁН"
        } else {
            "Автоперезапуск: выключен"
        }
        restartButton.text = if (restartArmed) {
            "ОСТАНОВИТЬ АВТОПЕРЕЗАПУСК"
        } else {
            "ВКЛЮЧИТЬ АВТОПЕРЕЗАПУСК"
        }
    }
}

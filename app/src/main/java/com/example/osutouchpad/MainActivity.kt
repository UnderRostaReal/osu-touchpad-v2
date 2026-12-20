package com.example.osutouchpad

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import rikka.shizuku.Shizuku

class MainActivity : AppCompatActivity() {

    private var zoneW = 360
    private var zoneH = 240
    private lateinit var statusText: TextView

    private val permListener = Shizuku.OnRequestPermissionResultListener { _, grantResult ->
        updateStatus(
            if (grantResult == PackageManager.PERMISSION_GRANTED) "Shizuku: доступ разрешён"
            else "Shizuku: доступ отклонён"
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Shizuku.addRequestPermissionResultListener(permListener)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 80, 48, 48)
        }

        statusText = TextView(this).apply {
            textSize = 16f
            text = "Готово к настройке"
        }

        val wLabel = TextView(this).apply { text = "Ширина зоны: $zoneW px" }
        val wSeek = SeekBar(this).apply {
            max = 800
            progress = zoneW
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, f: Boolean) {
                    zoneW = p.coerceAtLeast(120)
                    wLabel.text = "Ширина зоны: $zoneW px"
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }

        val hLabel = TextView(this).apply { text = "Высота зоны: $zoneH px" }
        val hSeek = SeekBar(this).apply {
            max = 600
            progress = zoneH
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, f: Boolean) {
                    zoneH = p.coerceAtLeast(100)
                    hLabel.text = "Высота зоны: $zoneH px"
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }

        val btnOverlay = Button(this).apply {
            text = "1. Разрешить поверх других окон"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName")
                        )
                    )
                } else {
                    updateStatus("Разрешение поверх окон уже есть")
                }
            }
        }

        val btnShizuku = Button(this).apply {
            text = "2. Запросить доступ Shizuku"
            setOnClickListener {
                if (!Shizuku.pingBinder()) {
                    updateStatus("Сначала запусти Shizuku!")
                } else if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                    updateStatus("Shizuku уже разрешён")
                } else {
                    Shizuku.requestPermission(100)
                }
            }
        }

        val btnStart = Button(this).apply {
            text = "3. Запустить зону"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    updateStatus("Нет разрешения поверх окон")
                    return@setOnClickListener
                }
                val i = Intent(this@MainActivity, OverlayService::class.java).apply {
                    putExtra("zone_w", zoneW)
                    putExtra("zone_h", zoneH)
                }
                startForegroundService(i)
                updateStatus("Зона запущена")
            }
        }

        val btnStop = Button(this).apply {
            text = "Остановить зону"
            setOnClickListener {
                stopService(Intent(this@MainActivity, OverlayService::class.java))
                updateStatus("Зона остановлена")
            }
        }

        listOf(statusText, wLabel, wSeek, hLabel, hSeek, btnOverlay, btnShizuku, btnStart, btnStop)
            .forEach { root.addView(it) }
        setContentView(root)
    }

    private fun updateStatus(msg: String) {
        statusText.text = msg
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permListener)
        super.onDestroy()
    }
}

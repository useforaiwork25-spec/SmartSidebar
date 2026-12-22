package com.smartsidebar.app

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import rikka.shizuku.Shizuku

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == 1001) {
                if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    Toast.makeText(this, "Shizuku permission granted!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Shizuku permission denied", Toast.LENGTH_SHORT).show()
                }
                updateStatus()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Shizuku.addRequestPermissionResultListener(permissionResultListener)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(0xFF0A0B0E.toInt())
            setPadding(64, 64, 64, 64)
        }

        val title = TextView(this).apply {
            text = "Smart Sidebar"
            textSize = 26f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 24)
        }

        statusText = TextView(this).apply {
            textSize = 15f
            setTextColor(0xB3FFFFFF.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 48)
        }

        val btnOverlay = Button(this).apply {
            text = "1. Grant Overlay Permission"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                    startActivity(intent)
                } else {
                    Toast.makeText(this@MainActivity, "Overlay already granted!", Toast.LENGTH_SHORT).show()
                }
            }
        }

        val btnShizuku = Button(this).apply {
            text = "2. Grant Shizuku Permission"
            setOnClickListener {
                try {
                    if (!Shizuku.pingBinder()) {
                        Toast.makeText(this@MainActivity, "Pehle Shizuku app start karo!", Toast.LENGTH_SHORT).show()
                    } else if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                        Toast.makeText(this@MainActivity, "Shizuku already granted!", Toast.LENGTH_SHORT).show()
                    } else {
                        Shizuku.requestPermission(1001)
                    }
                } catch (e: Exception) {
                    Toast.makeText(this@MainActivity, "Shizuku error: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }

        val btnStart = Button(this).apply {
            text = "Start Sidebar"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    Toast.makeText(this@MainActivity, "Pehle Overlay permission do!", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val intent = Intent(this@MainActivity, SidebarService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(intent)
                } else {
                    startService(intent)
                }
                Toast.makeText(this@MainActivity, "Sidebar started!", Toast.LENGTH_SHORT).show()
            }
        }

        val btnStop = Button(this).apply {
            text = "Stop Sidebar"
            setOnClickListener {
                stopService(Intent(this@MainActivity, SidebarService::class.java))
                Toast.makeText(this@MainActivity, "Sidebar stopped", Toast.LENGTH_SHORT).show()
            }
        }

        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            setMargins(0, 14, 0, 14)
        }

        root.addView(title)
        root.addView(statusText)
        root.addView(btnOverlay, lp)
        root.addView(btnShizuku, lp)
        root.addView(btnStart, lp)
        root.addView(btnStop, lp)

        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
    }

    private fun updateStatus() {
        val overlayOk = Settings.canDrawOverlays(this)
        val shizukuRunning = try { Shizuku.pingBinder() } catch (_: Exception) { false }
        val shizukuOk = if (shizukuRunning) {
            try { Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED } catch (_: Exception) { false }
        } else false

        statusText.text = "Overlay: ${if (overlayOk) "ON" else "OFF"}\nShizuku: ${if (shizukuOk) "CONNECTED" else if (shizukuRunning) "PERMISSION NEEDED" else "NOT RUNNING"}"
    }

    override fun onDestroy() {
        super.onDestroy()
        Shizuku.removeRequestPermissionResultListener(permissionResultListener)
    }
}

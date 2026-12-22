package com.smartsidebar.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.app.NotificationCompat

class SidebarService : Service() {

    private lateinit var windowManager: WindowManager
    private var handleView: View? = null
    private var panelView: View? = null
    private lateinit var handleParams: WindowManager.LayoutParams
    private lateinit var panelParams: WindowManager.LayoutParams
    private var isPanelOpen = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        startForeground(1, createNotification())
        addHandleView()
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun overlayType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    private fun addHandleView() {
        val pill = View(this).apply {
            setBackgroundResource(R.drawable.bg_handle_pill)
        }

        val container = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(8), dp(2), dp(8))
            addView(pill, LinearLayout.LayoutParams(dp(5), dp(64)))
        }

        handleParams = WindowManager.LayoutParams(
            dp(16),
            dp(80),
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            y = -dp(40)
        }

        var initialY = 0
        var initialTouchY = 0f
        var initialTouchX = 0f
        var moved = false

        container.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialY = handleParams.y
                    initialTouchY = event.rawY
                    initialTouchX = event.rawX
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - initialTouchX
                    val dy = event.rawY - initialTouchY
                    if (Math.abs(dy) > dp(10)) {
                        handleParams.y = initialY + dy.toInt()
                        windowManager.updateViewLayout(handleView, handleParams)
                        moved = true
                    } else if (dx < -dp(24) && !isPanelOpen) {
                        openSidebarPanel()
                        moved = true
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        if (isPanelOpen) closeSidebarPanel() else openSidebarPanel()
                    }
                    true
                }
                else -> false
            }
        }

        handleView = container
        windowManager.addView(handleView, handleParams)
    }

    private fun openSidebarPanel() {
        if (isPanelOpen) return
        isPanelOpen = true

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_glass_panel)
            setPadding(dp(10), dp(14), dp(10), dp(14))
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val closeBtn = TextView(this).apply {
            text = "✕"
            textSize = 14f
            setTextColor(0xCCFFFFFF.toInt())
            setPadding(dp(8), dp(2), dp(8), dp(10))
            setOnClickListener { closeSidebarPanel() }
        }
        root.addView(closeBtn)

        val scrollView = ScrollView(this)
        val appsList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val recentApps = ShizukuRecentsHelper.getRecentApps(this, 10)
        if (recentApps.isEmpty()) {
            val emptyText = TextView(this).apply {
                text = if (ShizukuRecentsHelper.isShizukuReady()) "No apps" else "Shizuku\nOff"
                textSize = 10f
                setTextColor(0xAAFFFFFF.toInt())
                gravity = Gravity.CENTER
                setPadding(dp(4), dp(16), dp(4), dp(16))
            }
            appsList.addView(emptyText)
        } else {
            for (app in recentApps) {
                val iconView = ImageView(this).apply {
                    setImageDrawable(app.icon)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    contentDescription = app.label
                    setPadding(dp(2), dp(6), dp(2), dp(6))
                    setOnClickListener {
                        val launch = packageManager.getLaunchIntentForPackage(app.packageName)
                        if (launch != null) {
                            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                            startActivity(launch)
                        }
                        closeSidebarPanel()
                    }
                }
                appsList.addView(iconView, LinearLayout.LayoutParams(dp(44), dp(54)))
            }
        }

        scrollView.addView(appsList)
        root.addView(
            scrollView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        panelParams = WindowManager.LayoutParams(
            dp(72),
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            x = dp(10)
            y = handleParams.y
        }

        root.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_OUTSIDE) {
                closeSidebarPanel()
                true
            } else {
                false
            }
        }

        panelView = root
        windowManager.addView(panelView, panelParams)
        handleView?.visibility = View.GONE
    }

    private fun closeSidebarPanel() {
        if (!isPanelOpen) return
        isPanelOpen = false
        panelView?.let {
            windowManager.removeView(it)
            panelView = null
        }
        handleView?.visibility = View.VISIBLE
    }

    private fun createNotification(): Notification {
        val channelId = "smart_sidebar_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Smart Sidebar",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        return NotificationCompat.Builder(this, channelId)
            .setContentTitle("Smart Sidebar Active")
            .setContentText("Swipe or tap the edge pill for recent apps")
            .setSmallIcon(android.R.drawable.ic_menu_sort_by_size)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        closeSidebarPanel()
        handleView?.let {
            windowManager.removeView(it)
            handleView = null
        }
    }
}

package com.miapp.gamemanager

import android.accessibilityservice.AccessibilityService
import android.app.ActivityManager
import android.app.NotificationManager
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class GameOverlayService : AccessibilityService() {

    private lateinit var windowManager: WindowManager
    private var handleView: View? = null
    private var panelView: View? = null
    private var dndActive = false

    // Agrega aquí los nombres de paquete de tus juegos
    private val gamePackages = setOf(
        "com.dts.freefireth",        // Free Fire
        "com.dts.freefiremax",       // Free Fire MAX
        "com.activision.callofduty.shooter", // COD Mobile
        "com.tencent.ig",            // PUBG Mobile
        "com.miHoYo.GenshinImpact",  // Genshin Impact
        "com.roblox.client",         // Roblox
        "com.supercell.brawlstars"   // Brawl Stars
    )

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return

        // Ignorar eventos del propio sistema o de esta app
        if (pkg == packageName || pkg == "com.android.systemui") return

        if (gamePackages.contains(pkg)) {
            if (Settings.canDrawOverlays(this) && handleView == null && panelView == null) {
                showSideHandle()
            }
        } else {
            removeAllOverlays()
        }
    }

    override fun onInterrupt() {
        removeAllOverlays()
    }

    private fun showSideHandle() {
        val handle = TextView(this).apply {
            text = "▶"
            setTextColor(Color.WHITE)
            textSize = 14f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#CC0284C7"))
                cornerRadii = floatArrayOf(0f, 0f, 24f, 24f, 24f, 24f, 0f, 0f)
            }
            setOnClickListener {
                removeHandle()
                showGamePanel()
            }
        }

        val params = WindowManager.LayoutParams(
            54, 150,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            x = 0
            y = 0
        }

        handleView = handle
        windowManager.addView(handleView, params)
    }

    private fun showGamePanel() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#E60F172A"))
                cornerRadius = 32f
                setStroke(3, Color.parseColor("#38BDF8"))
            }
        }

        val ramText = TextView(this).apply {
            text = "RAM libre: ${getAvailableRamMB()} MB"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 15f
            setPadding(0, 0, 0, 20)
        }

        val btnBoost = Button(this).apply {
            text = "🚀 Liberar RAM"
            setOnClickListener {
                val before = getAvailableRamMB()
                freeRam()
                val after = getAvailableRamMB()
                ramText.text = "RAM libre: $after MB"
                Toast.makeText(
                    this@GameOverlayService,
                    "Optimizado: +${(after - before).coerceAtLeast(0)} MB liberados",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        val btnDnd = Button(this).apply {
            text = if (dndActive) "🔕 No Molestar: ON" else "🔔 No Molestar: OFF"
            setOnClickListener {
                toggleDnd()
                text = if (dndActive) "🔕 No Molestar: ON" else "🔔 No Molestar: OFF"
            }
        }

        val btnClose = Button(this).apply {
            text = "◀ Ocultar panel"
            setOnClickListener {
                removePanel()
                showSideHandle()
            }
        }

        container.addView(ramText)
        container.addView(btnBoost)
        container.addView(btnDnd)
        container.addView(btnClose)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            x = 16
            y = 0
        }

        panelView = container
        windowManager.addView(panelView, params)
    }

    private fun getAvailableRamMB(): Long {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        return mi.availMem / (1024 * 1024)
    }

    private fun freeRam() {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val processes = am.runningAppProcesses ?: return
        for (proc in processes) {
            for (pkg in proc.pkgList) {
                if (pkg != packageName && !gamePackages.contains(pkg)) {
                    am.killBackgroundProcesses(pkg)
                }
            }
        }
        System.gc()
    }

    private fun toggleDnd() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!nm.isNotificationPolicyAccessGranted) {
            Toast.makeText(this, "Otorga permiso de No Molestar en la app", Toast.LENGTH_SHORT).show()
            return
        }
        dndActive = !dndActive
        nm.setInterruptionFilter(
            if (dndActive) NotificationManager.INTERRUPTION_FILTER_PRIORITY
            else NotificationManager.INTERRUPTION_FILTER_ALL
        )
    }

    private fun removeHandle() {
        handleView?.let { windowManager.removeView(it) }
        handleView = null
    }

    private fun removePanel() {
        panelView?.let { windowManager.removeView(it) }
        panelView = null
    }

    private fun removeAllOverlays() {
        removeHandle()
        removePanel()
    }
}

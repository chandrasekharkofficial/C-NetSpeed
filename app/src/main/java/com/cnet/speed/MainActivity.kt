
package com.cnet.speed

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.net.TrafficStats
import android.provider.Settings
import android.content.Intent
import android.net.Uri
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import android.widget.Button
import android.widget.LinearLayout
import android.graphics.Color

class MainActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var speedView: TextView? = null

    private var lastRx = 0L
    private var lastTx = 0L

    private val updater = object : Runnable {
        override fun run() {

            val rx = TrafficStats.getTotalRxBytes()
            val tx = TrafficStats.getTotalTxBytes()

            if (lastRx >= 0 && lastTx >= 0) {
                val down = (rx - lastRx) / 1024.0
                val up = (tx - lastTx) / 1024.0

                speedView?.text =
                    "↓ ${formatSpeed(down)} ↑ ${formatSpeed(up)}"
            }

            lastRx = rx
            lastTx = tx

            handler.postDelayed(this, 1000)
        }
    }

    private fun formatSpeed(speed: Double): String {
        return if (speed >= 1024) {
            String.format("%.2f MB/s", speed / 1024)
        } else {
            String.format("%.1f KB/s", speed)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createMainScreen()
    }

    private fun createMainScreen() {

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(30, 40, 30, 40)
            setBackgroundColor(Color.WHITE)
        }

        val title = TextView(this).apply {
            text = "C-NetSpeed"
            textSize = 26f
            setTextColor(Color.BLACK)
        }

        val enableButton = Button(this).apply {
            text = "Enable Speed Display"
        }

        val disableButton = Button(this).apply {
            text = "Disable Speed Display"
        }

        layout.addView(title)
        layout.addView(enableButton)
        layout.addView(disableButton)

        setContentView(layout)

        enableButton.setOnClickListener {
            if (Settings.canDrawOverlays(this)) {
                showSpeed()
            } else {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            }
        }

        disableButton.setOnClickListener {
            removeSpeed()
        }
    }

    private fun showSpeed() {

        if (speedView != null) return

        windowManager =
            getSystemService(WINDOW_SERVICE) as WindowManager

        val overlay = TextView(this).apply {
            text = "↓ 0 KB/s ↑ 0 KB/s"
            textSize = 11f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.BLACK)
            setPadding(10, 7, 10, 7)
        }

        speedView = overlay

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        )

        params.gravity = Gravity.TOP or Gravity.END
        params.x = 90
        params.y = 10

        try {
            windowManager?.addView(overlay, params)

            lastRx = TrafficStats.getTotalRxBytes()
            lastTx = TrafficStats.getTotalTxBytes()

            handler.removeCallbacks(updater)
            handler.post(updater)

        } catch (e: Exception) {
            speedView = null
            e.printStackTrace()
        }
    }

    private fun removeSpeed() {

        handler.removeCallbacks(updater)

        speedView?.let {
            try {
                windowManager?.removeView(it)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        speedView = null
    }

    override fun onDestroy() {
        removeSpeed()
        super.onDestroy()
    }
}

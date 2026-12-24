
package com.cnet.speed

import android.Manifest
import android.app.Activity
import android.app.Service
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.net.TrafficStats
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.graphics.Color

class MainActivity : Activity() {

    private val permissionRequestCode = 101

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 50, 40, 40)
            setBackgroundColor(Color.WHITE)
        }

        val title = TextView(this).apply {
            text = "C-NetSpeed"
            textSize = 26f
            setTextColor(Color.BLACK)
        }

        val enable = Button(this).apply {
            text = "Enable Speed Display"
        }

        val disable = Button(this).apply {
            text = "Disable Speed Display"
        }

        layout.addView(title)
        layout.addView(enable)
        layout.addView(disable)
        setContentView(layout)

        enable.setOnClickListener {
            startSpeedService()
        }

        disable.setOnClickListener {
            stopService(Intent(this, SpeedService::class.java))
        }
    }

    private fun startSpeedService() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                permissionRequestCode
            )
            return
        }

        val intent = Intent(this, SpeedService::class.java)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(
            requestCode, permissions, grantResults
        )

        if (requestCode == permissionRequestCode &&
            grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED
        ) {
            startSpeedService()
        }
    }
}

class SpeedService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var lastTotal = 0L

    private val updater = object : Runnable {
        override fun run() {
            val total = TrafficStats.getTotalRxBytes() +
                    TrafficStats.getTotalTxBytes()

            val speed = if (lastTotal >= 0 && total >= lastTotal) {
                (total - lastTotal) / 1024.0
            } else {
                0.0
            }

            lastTotal = total

            val value = if (speed >= 1024) {
                String.format("%.2f MB/s", speed / 1024)
            } else {
                String.format("%.1f KB/s", speed)
            }

            val manager =
                getSystemService(NOTIFICATION_SERVICE) as NotificationManager

            val notification = Notification.Builder(this@SpeedService, CHANNEL)
                .setSmallIcon(android.R.drawable.stat_notify_sync_noanim)
                .setContentTitle(value)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .build()

            manager.notify(NOTIFICATION_ID, notification)

            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate() {
        super.onCreate()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL,
                "Network Speed",
                NotificationManager.IMPORTANCE_LOW
            )

            val manager =
                getSystemService(NOTIFICATION_SERVICE) as NotificationManager

            manager.createNotificationChannel(channel)
        }

        lastTotal = TrafficStats.getTotalRxBytes() +
                TrafficStats.getTotalTxBytes()

        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_notify_sync_noanim)
            .setContentTitle("0 KB/s")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()

        startForeground(NOTIFICATION_ID, notification)

        handler.post(updater)
    }

    override fun onDestroy() {
        handler.removeCallbacks(updater)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL = "cnet_speed_channel"
        private const val NOTIFICATION_ID = 101
    }
}

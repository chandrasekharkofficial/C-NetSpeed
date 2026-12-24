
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

    private val prefs by lazy {
        getSharedPreferences("daily_usage", MODE_PRIVATE)
    }

    private var lastTotal = 0L
    private var todayBytes = 0L
    private var currentDate = ""

    private val updater = object : Runnable {
        override fun run() {

            val today = getTodayDate()

            // Reset daily usage when date changes
            if (today != currentDate) {
                currentDate = today
                todayBytes = 0L

                prefs.edit()
                    .putString("date", today)
                    .putLong("today_bytes", 0L)
                    .apply()

                lastTotal = getTotalTraffic()
            }

            val total = getTotalTraffic()

            val delta = if (total >= lastTotal) {
                total - lastTotal
            } else {
                0L
            }

            lastTotal = total
            todayBytes += delta

            prefs.edit()
                .putLong("today_bytes", todayBytes)
                .apply()

            val speedText = formatSpeed(delta.toDouble())
            val usageText = formatUsage(todayBytes)

            updateNotification("$speedText · $usageText today")

            handler.postDelayed(this, 1000)
        }
    }

    private fun getTotalTraffic(): Long {
        val rx = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
        val tx = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
        return rx + tx
    }

    private fun formatSpeed(bytesPerSecond: Double): String {
        val kb = bytesPerSecond / 1024.0

        return if (kb >= 1000.0) {
            String.format(Locale.US, "%.1f MB/s", kb / 1000.0)
        } else {
            String.format(Locale.US, "%.0f KB/s", kb)
        }
    }

    private fun getTodayDate(): String {
        return SimpleDateFormat(
            "yyyy-MM-dd", Locale.US
        ).format(Date())
    }

    private fun formatUsage(bytes: Long): String {
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)

        return if (gb >= 1.0) {
            String.format(Locale.US, "%.2f GB", gb)
        } else {
            val mb = bytes / (1024.0 * 1024.0)
            String.format(Locale.US, "%.1f MB", mb)
        }
    }

    private fun updateNotification(value: String) {
        val manager =
            getSystemService(NOTIFICATION_SERVICE) as NotificationManager

        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_speed_notification)
            .setContentTitle(value)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()

        manager.notify(NOTIFICATION_ID, notification)
    }

    override fun onCreate() {
        super.onCreate()

        val channel = NotificationChannel(
            CHANNEL,
            "Network Speed",
            NotificationManager.IMPORTANCE_LOW
        )

        val manager =
            getSystemService(NOTIFICATION_SERVICE) as NotificationManager

        manager.createNotificationChannel(channel)

        currentDate = getTodayDate()

        val savedDate = prefs.getString("date", "")

        todayBytes = if (savedDate == currentDate) {
            prefs.getLong("today_bytes", 0L)
        } else {
            prefs.edit()
                .putString("date", currentDate)
                .putLong("today_bytes", 0L)
                .apply()
            0L
        }

        lastTotal = getTotalTraffic()

        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_speed_notification)
            .setContentTitle("0 KB/s · ${formatUsage(todayBytes)} today")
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

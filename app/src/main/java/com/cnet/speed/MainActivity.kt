
package com.cnet.speed

import android.Manifest
import android.app.Activity
import android.app.Service
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.AppOpsManager
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.ConnectivityManager
import android.net.TrafficStats
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.graphics.Color
import android.widget.RemoteViews
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.Executors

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
            if (!hasUsageAccess()) {
                startActivity(
                    Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                )
            } else {
                startSpeedService()
            }
        }

        disable.setOnClickListener {
            stopService(Intent(this, SpeedService::class.java))
        }
    }

    private fun hasUsageAccess(): Boolean {
        val appOps = getSystemService(
            Context.APP_OPS_SERVICE
        ) as AppOpsManager

        val mode = appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            packageName
        )

        return mode == AppOpsManager.MODE_ALLOWED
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
    private val executor = Executors.newSingleThreadExecutor()

    private var lastTotal = 0L
    private var mobileBytes = 0L
    private var wifiBytes = 0L

    private val updater = object : Runnable {
        override fun run() {
            val total = getTotalTraffic()

            val delta = if (total >= lastTotal) {
                total - lastTotal
            } else {
                0L
            }

            lastTotal = total

            updateNotification(formatSpeed(delta.toDouble()))

            handler.postDelayed(this, 1000)
        }
    }

    private val usageUpdater = object : Runnable {
        override fun run() {
            refreshDailyUsage()
            handler.postDelayed(this, 60_000)
        }
    }

    private fun getTotalTraffic(): Long {
        val rx = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
        val tx = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
        return rx + tx
    }

    private fun refreshDailyUsage() {
        executor.execute {
            try {
                val manager = getSystemService(
                    Context.NETWORK_STATS_SERVICE
                ) as NetworkStatsManager

                val calendar = Calendar.getInstance()
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)

                val startTime = calendar.timeInMillis
                val endTime = System.currentTimeMillis()

                val mobile = manager.querySummaryForDevice(
                    ConnectivityManager.TYPE_MOBILE,
                    null,
                    startTime,
                    endTime
                )

                val wifi = manager.querySummaryForDevice(
                    ConnectivityManager.TYPE_WIFI,
                    null,
                    startTime,
                    endTime
                )

                mobileBytes = mobile.rxBytes + mobile.txBytes
                wifiBytes = wifi.rxBytes + wifi.txBytes

            } catch (e: Exception) {
                // Keep the last successfully retrieved values.
            }
        }
    }

    private fun formatSpeed(bytesPerSecond: Double): String {
        val kb = bytesPerSecond / 1024.0

        return if (kb >= 1000.0) {
            String.format(Locale.US, "%.1f MB/s", kb / 1000.0)
        } else {
            String.format(Locale.US, "%.0f KB/s", kb)
        }
    }

    // Always display usage in GB.
    private fun formatUsage(bytes: Long): String {
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)
        return String.format(Locale.US, "%.2f GB", gb)
    }

    private fun createNotification(speed: String): Notification {

        val views = RemoteViews(
            packageName,
            R.layout.notification_speed
        )

        val isDarkMode =
            (resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

        val textColor = if (isDarkMode) {
            Color.WHITE
        } else {
            Color.BLACK
        }

        val secondaryColor = if (isDarkMode) {
            Color.LTGRAY
        } else {
            Color.DKGRAY
        }

        views.setTextViewText(R.id.speed_text, speed)

        views.setTextColor(R.id.speed_text, textColor)

        views.setTextViewText(
            R.id.mobile_text,
            formatUsage(mobileBytes)
        )

        views.setTextColor(R.id.mobile_text, textColor)

        views.setTextViewText(
            R.id.wifi_text,
            formatUsage(wifiBytes)
        )

        views.setTextColor(R.id.wifi_text, textColor)

        views.setTextColor(
            R.id.today_text,
            secondaryColor
        )

        views.setImageViewResource(
            R.id.mobile_icon,
            R.drawable.ic_mobile_data
        )

        views.setImageViewResource(
            R.id.wifi_icon,
            R.drawable.ic_wifi_usage
        )

        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_speed_notification)
            .setCustomContentView(views)
            .setCustomBigContentView(views)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun updateNotification(speed: String) {
        val manager =
            getSystemService(NOTIFICATION_SERVICE) as NotificationManager

        manager.notify(
            NOTIFICATION_ID,
            createNotification(speed)
        )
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

        lastTotal = getTotalTraffic()

        startForeground(
            NOTIFICATION_ID,
            createNotification("0 KB/s")
        )

        refreshDailyUsage()
        handler.post(updater)
        handler.postDelayed(usageUpdater, 60_000)
    }

    override fun onDestroy() {
        handler.removeCallbacks(updater)
        handler.removeCallbacks(usageUpdater)
        executor.shutdown()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL = "cnet_speed_channel"
        private const val NOTIFICATION_ID = 101
    }
}

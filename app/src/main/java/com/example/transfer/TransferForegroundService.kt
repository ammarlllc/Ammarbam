package com.example.transfer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R

class TransferForegroundService : Service() {

  companion object {
    const val CHANNEL_ID = "ammar_share_transfer_channel"
    const val NOTIFICATION_ID = 4825
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_TEXT = "extra_text"
    const val EXTRA_PROGRESS = "extra_progress"

    @Volatile private var isServiceActive: Boolean = false

    fun start(context: Context, title: String, text: String, progressPercent: Int = -1) {
      val intent =
        Intent(context, TransferForegroundService::class.java).apply {
          putExtra(EXTRA_TITLE, title)
          putExtra(EXTRA_TEXT, text)
          putExtra(EXTRA_PROGRESS, progressPercent)
        }
      try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          context.startForegroundService(intent)
        } else {
          context.startService(intent)
        }
      } catch (_: Exception) {}
    }

    fun updateProgress(context: Context, title: String, text: String, progressPercent: Int) {
      if (!isServiceActive) return
      try {
        val nm =
          context.applicationContext.getSystemService(Context.NOTIFICATION_SERVICE)
            as? NotificationManager ?: return
        nm.notify(
          NOTIFICATION_ID,
          buildNotificationStatic(context.applicationContext, title, text, progressPercent),
        )
      } catch (_: Throwable) {}
    }

    fun stop(context: Context) {
      isServiceActive = false
      try {
        context.stopService(Intent(context, TransferForegroundService::class.java))
      } catch (_: Exception) {}
    }

    private fun buildNotificationStatic(
      context: Context,
      title: String,
      text: String,
      progressPercent: Int,
    ): Notification {
      val launchIntent =
        Intent(context, MainActivity::class.java).apply {
          flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
      val piFlags =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
          PendingIntent.FLAG_UPDATE_CURRENT
        }
      val pendingIntent = PendingIntent.getActivity(context, 0, launchIntent, piFlags)

      val builder =
        NotificationCompat.Builder(context, CHANNEL_ID)
          .setSmallIcon(R.mipmap.ic_launcher)
          .setContentTitle(title)
          .setContentText(text)
          .setContentIntent(pendingIntent)
          .setOngoing(true)
          .setOnlyAlertOnce(true)
          .setPriority(NotificationCompat.PRIORITY_LOW)
          .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)

      if (progressPercent in 0..100) {
        builder.setProgress(100, progressPercent, false)
      }
      return builder.build()
    }
  }

  override fun onCreate() {
    super.onCreate()
    try {
      createNotificationChannel()
    } catch (_: Throwable) {}
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    try {
      isServiceActive = true
      val title = intent?.getStringExtra(EXTRA_TITLE) ?: "Fast Share"
      val text = intent?.getStringExtra(EXTRA_TEXT) ?: "Turbo transfer engine active"
      val pct = intent?.getIntExtra(EXTRA_PROGRESS, -1) ?: -1
      val notification = buildNotificationStatic(this, title, text, pct)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        startForeground(
          NOTIFICATION_ID,
          notification,
          ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )
      } else {
        startForeground(NOTIFICATION_ID, notification)
      }
    } catch (_: Throwable) {
      isServiceActive = false
      stopSelf()
    }
    return START_NOT_STICKY
  }

  override fun onDestroy() {
    isServiceActive = false
    super.onDestroy()
  }

  override fun onBind(intent: Intent?): IBinder? = null

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
      val channel =
        NotificationChannel(
            CHANNEL_ID,
            "Fast Share Transfers",
            NotificationManager.IMPORTANCE_LOW,
          )
          .apply { description = "Keeps high-speed transfers alive even when screen is off" }
      nm.createNotificationChannel(channel)
    }
  }
}

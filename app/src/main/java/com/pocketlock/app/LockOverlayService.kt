package com.pocketlock.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ProgressBar
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat

class LockOverlayService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var unlockProgress: ProgressBar? = null

    private var holdStartedAt = 0L
    private var holding = false

    private val progressTicker = object : Runnable {
        override fun run() {
            if (!holding) return
            val elapsed = SystemClock.uptimeMillis() - holdStartedAt
            val progress = ((elapsed.toFloat() / UNLOCK_HOLD_MS) * 100f).toInt().coerceIn(0, 100)
            unlockProgress?.progress = progress
            if (elapsed >= UNLOCK_HOLD_MS) {
                unlock()
            } else {
                handler.postDelayed(this, 16L)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_UNLOCK -> {
                unlock()
                return START_NOT_STICKY
            }
            else -> {
                if (overlayView == null) {
                    startAsForeground()
                    if (showOverlay()) {
                        isRunning = true
                        notifyStateChanged()
                    } else {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    }
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        removeOverlay()
        isRunning = false
        notifyStateChanged()
        super.onDestroy()
    }

    private fun startAsForeground() {
        createChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val unlockIntent = Intent(this, LockOverlayService::class.java).apply {
            action = ACTION_UNLOCK
        }
        val unlockPending = PendingIntent.getService(
            this,
            1,
            unlockIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_lock_notification)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_text))
            .setContentIntent(openApp)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(0, getString(R.string.notification_unlock), unlockPending)
            .build()
    }

    private fun showOverlay(): Boolean {
        return try {
            val inflater = LayoutInflater.from(this)
            val view = inflater.inflate(R.layout.overlay_lock, null)
            unlockProgress = view.findViewById(R.id.unlockProgress)

            // Invisible cover: block all touches; hold anywhere to unlock.
            view.setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        beginHold(event.x, event.y)
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        cancelHold()
                        true
                    }
                    else -> true
                }
            }

            val layoutParams = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }

            windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
            windowManager?.addView(view, layoutParams)
            overlayView = view
            true
        } catch (error: Exception) {
            Log.e(TAG, "Failed to show touch-lock overlay", error)
            Toast.makeText(this, R.string.overlay_failed, Toast.LENGTH_LONG).show()
            removeOverlay()
            false
        }
    }

    private fun beginHold(x: Float, y: Float) {
        holding = true
        holdStartedAt = SystemClock.uptimeMillis()
        unlockProgress?.let { progress ->
            progress.progress = 0
            progress.visibility = View.VISIBLE
            val size = progress.layoutParams.width.takeIf { it > 0 }?.toFloat()
                ?: (140f * resources.displayMetrics.density)
            // Center on finger; large ring stays visible around the fingertip.
            progress.translationX = x - size / 2f
            progress.translationY = y - size / 2f

        }
        handler.removeCallbacks(progressTicker)
        handler.post(progressTicker)
    }

    private fun cancelHold() {
        holding = false
        handler.removeCallbacks(progressTicker)
        unlockProgress?.progress = 0
        unlockProgress?.visibility = View.INVISIBLE
    }

    private fun unlock() {
        cancelHold()
        vibrateUnlock()
        removeOverlay()
        isRunning = false
        notifyStateChanged()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun notifyStateChanged() {
        sendBroadcast(Intent(ACTION_STATE_CHANGED).setPackage(packageName))
        LockTileService.requestUpdate(this)
    }

    private fun removeOverlay() {
        handler.removeCallbacks(progressTicker)
        overlayView?.let { view ->
            try {
                windowManager?.removeView(view)
            } catch (_: IllegalArgumentException) {
                // Already detached.
            }
        }
        overlayView = null
        unlockProgress = null
    }

    private fun vibrateUnlock() {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = getSystemService(VibratorManager::class.java)
            manager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Vibrator::class.java)
        }
        vibrator?.vibrate(VibrationEffect.createOneShot(40, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    companion object {
        private const val TAG = "TouchLock"
        const val ACTION_UNLOCK = "com.pocketlock.app.action.UNLOCK"
        const val ACTION_STATE_CHANGED = "com.pocketlock.app.action.STATE_CHANGED"
        private const val CHANNEL_ID = "touch_lock"
        private const val NOTIFICATION_ID = 42
        private const val UNLOCK_HOLD_MS = 2000L

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context) {
            val intent = Intent(context, LockOverlayService::class.java)
            context.startForegroundService(intent)
        }

        fun unlock(context: Context) {
            val intent = Intent(context, LockOverlayService::class.java).apply {
                action = ACTION_UNLOCK
            }
            context.startService(intent)
        }
    }
}

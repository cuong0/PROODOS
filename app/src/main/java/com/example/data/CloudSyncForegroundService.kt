package com.example.data

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Foreground Service (dataSync) keeps active cloud synchronization running smoothly
 * even when the user presses Home or switches to another app, then stops itself
 * automatically once all pending cloud sync operations finish.
 */
class CloudSyncForegroundService : Service() {

    companion object {
        private const val TAG = "CloudSyncFGS"
        private const val CHANNEL_ID = "proodos_cloud_sync_channel"
        private const val NOTIFICATION_ID = 4201
        private const val ACTION_START_SYNC = "com.example.action.START_CLOUD_SYNC"
        private const val ACTION_UPDATE_NOTIFICATION = "com.example.action.UPDATE_CLOUD_SYNC_NOTIFICATION"
        private const val ACTION_STOP_SYNC = "com.example.action.STOP_CLOUD_SYNC"

        private val isAppInForeground = AtomicBoolean(false)
        private val isServiceRunning = AtomicBoolean(false)

        fun setAppInForeground(inForeground: Boolean) {
            isAppInForeground.set(inForeground)
        }

        fun isRunning(): Boolean = isServiceRunning.get()

        /**
         * Verifies runtime POST_NOTIFICATIONS permission on Android 13+ (API 33+)
         * before posting or updating sync progress notifications.
         */
        fun hasNotificationPermission(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                try {
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                } catch (_: Exception) {
                    false
                }
            } else {
                true
            }
        }

        fun ensureStarted(context: Context) {
            val appCtx = context.applicationContext
            if (isServiceRunning.get()) return
            val intent = Intent(appCtx, CloudSyncForegroundService::class.java).apply {
                action = ACTION_START_SYNC
            }
            try {
                ContextCompat.startForegroundService(appCtx, intent)
            } catch (se: SecurityException) {
                Log.w(TAG, "SecurityException starting CloudSyncForegroundService; sync continues in background", se)
            } catch (e: Exception) {
                // On Android 12+, ForegroundServiceStartNotAllowedException can be thrown
                // if triggered from a background-only event. Log and allow coroutine to proceed.
                Log.w(TAG, "Unable to start CloudSyncForegroundService from current state", e)
            }
        }

        fun onAppMovedToBackground(context: Context) {
            val appCtx = context.applicationContext
            val syncManager = FirestoreSyncManager.getInstanceOrNull()
            if (syncManager != null && syncManager.hasActiveSyncWork()) {
                if (!isServiceRunning.get()) {
                    // Start while activity is still transitioning out of foreground
                    ensureStarted(appCtx)
                } else {
                    val updateIntent = Intent(appCtx, CloudSyncForegroundService::class.java).apply {
                        action = ACTION_UPDATE_NOTIFICATION
                    }
                    try {
                        appCtx.startService(updateIntent)
                    } catch (se: SecurityException) {
                        Log.w(TAG, "SecurityException refreshing foreground sync notification", se)
                    } catch (e: Exception) {
                        Log.w(TAG, "Unable to refresh foreground sync notification", e)
                    }
                }
            }
            isAppInForeground.set(false)
        }

        fun requestStop(context: Context) {
            if (!isServiceRunning.get()) return
            val appCtx = context.applicationContext
            try {
                appCtx.stopService(Intent(appCtx, CloudSyncForegroundService::class.java))
            } catch (se: SecurityException) {
                Log.w(TAG, "SecurityException stopping CloudSyncForegroundService", se)
            } catch (e: Exception) {
                Log.w(TAG, "Unable to stop CloudSyncForegroundService", e)
            }
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isServiceRunning.set(true)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val syncManager = FirestoreSyncManager.getInstance(
            applicationContext,
            AppDatabase.getDatabase(applicationContext)
        )
        val currentMessage = syncManager.syncProgressMessage.value
        val showImmediately = !isAppInForeground.get() || intent?.action == ACTION_UPDATE_NOTIFICATION
        promoteToForeground(currentMessage, showImmediately = showImmediately)

        if (intent?.action == ACTION_STOP_SYNC && !syncManager.hasActiveSyncWork()) {
            stopServiceCleanly(startId)
            return START_NOT_STICKY
        }

        if (monitorJob?.isActive != true) {
            startMonitoringSync(syncManager)
        }
        return START_NOT_STICKY
    }

    private fun promoteToForeground(message: String?, showImmediately: Boolean) {
        val canPostNotification = hasNotificationPermission(this)
        if (!canPostNotification) {
            Log.i(TAG, "POST_NOTIFICATIONS not granted; promoting dataSync service silently")
        }
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        try {
            val notification = buildNotification(message, showImmediately = showImmediately && canPostNotification)
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, serviceType)
        } catch (se: SecurityException) {
            Log.w(TAG, "SecurityException while calling startForeground; stopping foreground wrapper safely", se)
            stopServiceCleanly(null)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to promote CloudSyncForegroundService to foreground", e)
            stopServiceCleanly(null)
        }
    }

    private fun startMonitoringSync(syncManager: FirestoreSyncManager) {
        monitorJob = serviceScope.launch {
            val notificationUpdater = launch {
                var lastMessage: String? = null
                syncManager.syncProgressMessage.collect { msg ->
                    if (msg != lastMessage) {
                        lastMessage = msg
                        updateNotification(msg)
                    }
                }
            }

            try {
                // Brief initial grace window so rapid foreground dispatches register before checking idle state
                delay(500L)

                while (isActive) {
                    if (syncManager.activeUserId == null) {
                        break
                    }
                    if (syncManager.activeSyncOperationCount() > 0) {
                        delay(400L)
                        continue
                    }

                    // All explicit upload coroutines have completed; wait for Firestore SDK to flush queued writes if online
                    if (syncManager.isNetworkAvailable() && syncManager.hasPendingCloudWrites()) {
                        syncManager.awaitPendingCloudWritesIfOnline(timeoutMs = 20_000L)
                    }

                    // Stabilization window in case chained sync calls (e.g. product stock after import order) just started
                    delay(1_000L)
                    if (syncManager.activeUserId == null) {
                        break
                    }
                    val stillBusy = syncManager.activeSyncOperationCount() > 0 ||
                        (syncManager.isNetworkAvailable() && syncManager.hasPendingCloudWrites())
                    if (!stillBusy) {
                        break
                    }
                }

                syncManager.notifyBackgroundFlushComplete()
            } catch (e: Exception) {
                Log.w(TAG, "Cloud sync monitor ended with exception", e)
            } finally {
                notificationUpdater.cancel()
                withContext(Dispatchers.Main) {
                    stopServiceCleanly(null)
                }
            }
        }
    }

    private fun updateNotification(message: String?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        try {
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (!notificationManager.areNotificationsEnabled()) {
                return
            }
            notificationManager.notify(
                NOTIFICATION_ID,
                buildNotification(message, showImmediately = !isAppInForeground.get())
            )
        } catch (se: SecurityException) {
            Log.w(TAG, "Notification permission denied while updating sync notification", se)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to update sync notification", e)
        }
    }

    private fun buildNotification(message: String?, showImmediately: Boolean): Notification {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentText = message?.takeIf { it.isNotBlank() }
            ?: "Đang đồng bộ dữ liệu lên đám mây, sẽ tự động dừng khi hoàn tất"

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("Đang đồng bộ hóa dữ liệu")
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setProgress(0, 0, true)
            .setContentIntent(pendingIntent)

        builder.setForegroundServiceBehavior(
            if (showImmediately) {
                NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE
            } else {
                NotificationCompat.FOREGROUND_SERVICE_DEFERRED
            }
        )

        return builder.build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Đồng bộ hóa đám mây",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Giữ tiến trình đồng bộ hóa dữ liệu lên đám mây chạy ổn định ở chế độ nền cho đến khi hoàn tất"
                    setShowBadge(false)
                }
                val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                notificationManager?.createNotificationChannel(channel)
            } catch (se: SecurityException) {
                Log.w(TAG, "SecurityException creating sync notification channel", se)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to create sync notification channel", e)
            }
        }
    }

    private fun stopServiceCleanly(startId: Int?) {
        try {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        } catch (se: SecurityException) {
            Log.w(TAG, "SecurityException stopping foreground state", se)
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping foreground state", e)
        }
        isServiceRunning.set(false)
        try {
            if (startId != null) {
                stopSelf(startId)
            } else {
                stopSelf()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping CloudSyncForegroundService", e)
        }
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        Log.w(TAG, "CloudSyncForegroundService hit system timeout (type=$fgsType); stopping cleanly")
        stopServiceCleanly(startId)
    }

    override fun onDestroy() {
        isServiceRunning.set(false)
        monitorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }
}

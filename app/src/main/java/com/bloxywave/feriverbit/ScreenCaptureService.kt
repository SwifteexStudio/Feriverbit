package com.bloxywave.feriverbit

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.util.DisplayMetrics
import android.view.WindowManager
import java.io.ByteArrayOutputStream

class ScreenCaptureService : Service() {
    private var projection: MediaProjection? = null
    private var reader: ImageReader? = null
    private var display: VirtualDisplay? = null
    private var worker: HandlerThread? = null
    private var handler: Handler? = null
    private var captureTask: Runnable? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopCapture()
            stopSelf()
            return START_NOT_STICKY
        }
        if (isActive) return START_NOT_STICKY
        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED) ?: Activity.RESULT_CANCELED
        val data = if (Build.VERSION.SDK_INT >= 33) intent?.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
            else @Suppress("DEPRECATION") intent?.getParcelableExtra(EXTRA_RESULT_DATA)
        if (resultCode != Activity.RESULT_OK || data == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        startForegroundCompat()
        try {
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projection = manager.getMediaProjection(resultCode, data)
            projection?.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() { stopCapture(); stopSelf() }
            }, Handler(mainLooper))
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            (getSystemService(WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(metrics)
            val width = metrics.widthPixels.coerceAtMost(1440)
            val height = (metrics.heightPixels * (width.toFloat() / metrics.widthPixels)).toInt()
            reader = ImageReader.newInstance(width, height, android.graphics.PixelFormat.RGBA_8888, 2)
            display = projection?.createVirtualDisplay("KrixAI screen", width, height, metrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader?.surface, null, null)
            worker = HandlerThread("KrixScreenCapture").also { it.start() }
            handler = Handler(worker!!.looper)
            isActive = true
            val task = object : Runnable {
                override fun run() {
                    try {
                        val image = reader?.acquireLatestImage()
                        if (image != null) {
                            image.use {
                                val plane = it.planes[0]
                                val buffer = plane.buffer
                                val pixelStride = plane.pixelStride
                                val rowStride = plane.rowStride
                                val rowPadding = rowStride - pixelStride * width
                                val full = Bitmap.createBitmap(width + rowPadding / pixelStride, height, Bitmap.Config.ARGB_8888)
                                full.copyPixelsFromBuffer(buffer)
                                val cropped = Bitmap.createBitmap(full, 0, 0, width, height)
                                val output = ByteArrayOutputStream()
                                cropped.compress(Bitmap.CompressFormat.JPEG, 55, output)
                                latestJpeg = output.toByteArray()
                                full.recycle()
                                cropped.recycle()
                            }
                        }
                    } catch (_: Exception) { }
                    handler?.postDelayed(this, 1000L)
                }
            }
            captureTask = task
            handler?.post(task)
            sendBroadcast(Intent(ACTION_STATE).setPackage(packageName))
        } catch (e: Exception) {
            stopCapture()
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun startForegroundCompat() {
        val channelId = "krix_screen_capture"
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(channelId, "KrixAI screen sharing", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val notification = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, channelId) else Notification.Builder(this)
        notification.setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("KrixAI screen sharing")
            .setContentText("Your screen is being captured. Tap Stop in KrixAI to end sharing.")
            .setOngoing(true)
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(7103, notification.build(), android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else startForeground(7103, notification.build())
    }

    private fun stopCapture() {
        isActive = false
        handler?.removeCallbacksAndMessages(null)
        captureTask = null
        display?.release(); display = null
        reader?.close(); reader = null
        projection?.stop(); projection = null
        worker?.quitSafely(); worker = null; handler = null
        latestJpeg = null
        sendBroadcast(Intent(ACTION_STATE).setPackage(packageName))
    }

    override fun onDestroy() {
        stopCapture()
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.bloxywave.feriverbit.KRIX_STOP_CAPTURE"
        const val ACTION_STATE = "com.bloxywave.feriverbit.KRIX_CAPTURE_STATE"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"
        @Volatile var isActive = false
            private set
        @Volatile var latestJpeg: ByteArray? = null
            private set
    }
}

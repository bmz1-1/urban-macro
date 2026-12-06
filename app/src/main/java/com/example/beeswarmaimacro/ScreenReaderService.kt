package com.example.beeswarmaimacro

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Notification.Builder
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import android.content.pm.ServiceInfo
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

class ScreenReaderService : Service() {
    private val preferences by lazy {
        getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    }
    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            stopMessage = "Screen capture was stopped by Android."
            stopSelf()
        }
    }

    private lateinit var workerThread: HandlerThread
    private lateinit var workerHandler: Handler
    private val textRecognizerDelegate = lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }
    private val textRecognizer by textRecognizerDelegate
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    @Volatile private var paused = false
    @Volatile private var reviewAfterConvertRequested = false
    @Volatile private var processingFrame = false
    private var frameProcessingScheduled = false
    private var lastFrameTime = 0L
    private var stopMessage = "Screen scan stopped."

    override fun onCreate() {
        super.onCreate()
        workerThread = HandlerThread("BeeSwarmScreenReader").apply { start() }
        workerHandler = Handler(workerThread.looper)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        when (action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_PAUSE, ACTION_RESUME, ACTION_REVIEW_AFTER_CONVERT -> {
                if (projection == null) {
                    saveState("Screen scan is not active.", active = false, isPaused = false)
                    stopSelf()
                    return START_NOT_STICKY
                }
                when (action) {
                    ACTION_PAUSE -> {
                        paused = true
                        saveState("Screen scan paused.", active = true, isPaused = true)
                    }
                    ACTION_RESUME -> {
                        paused = false
                        saveState("Scanning game screen on this device.", active = true, isPaused = false)
                    }
                    ACTION_REVIEW_AFTER_CONVERT -> {
                        paused = false
                        reviewAfterConvertRequested = true
                        saveState("Checking the screen for quest and upgrade options.", active = true, isPaused = false)
                    }
                }
                return START_NOT_STICKY
            }
        }

        if (projection != null) return START_NOT_STICKY

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
            ?: Activity.RESULT_CANCELED
        val projectionData = getProjectionData(intent)
        if (resultCode != Activity.RESULT_OK || projectionData == null) {
            stopMessage = "Screen-capture permission was not provided."
            saveState(stopMessage, active = false, isPaused = false)
            stopSelf()
            return START_NOT_STICKY
        }

        reviewAfterConvertRequested =
            intent?.getBooleanExtra(EXTRA_REVIEW_AFTER_START, false) ?: false

        startForegroundForScreenCapture()
        startScreenCapture(resultCode, projectionData)
        return START_NOT_STICKY
    }

    private fun startScreenCapture(resultCode: Int, projectionData: Intent) {
        val projectionManager =
            getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        try {
            projection = projectionManager.getMediaProjection(resultCode, projectionData)
            val activeProjection = projection
                ?: throw IllegalStateException("Android did not create a screen-capture session.")
            activeProjection.registerCallback(projectionCallback, workerHandler)

            val metrics = resources.displayMetrics
            val width = metrics.widthPixels
            val height = metrics.heightPixels
            imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
            imageReader?.setOnImageAvailableListener(::scheduleFrameProcessing, workerHandler)
            virtualDisplay = activeProjection.createVirtualDisplay(
                "BeeSwarmScreenReader",
                width,
                height,
                metrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                imageReader?.surface,
                null,
                workerHandler
            )
            if (virtualDisplay == null) {
                throw IllegalStateException("Android could not create the screen-capture display.")
            }
            saveState(
                if (reviewAfterConvertRequested) {
                    "Checking the screen for quest and upgrade options."
                } else {
                    "Scanning game screen on this device."
                },
                active = true,
                isPaused = false
            )
        } catch (error: SecurityException) {
            Log.e(TAG, "Screen capture permission was rejected.", error)
            stopMessage = "Android rejected screen capture. Grant permission and try again."
            stopSelf()
        } catch (error: IllegalStateException) {
            Log.e(TAG, "Could not start screen capture.", error)
            stopMessage = "Screen capture could not start: ${error.message ?: "unknown error"}"
            stopSelf()
        }
    }

    private fun scheduleFrameProcessing(reader: ImageReader) {
        if (frameProcessingScheduled) return
        frameProcessingScheduled = true
        val elapsed = SystemClock.elapsedRealtime() - lastFrameTime
        val delay = if (reviewAfterConvertRequested) {
            0L
        } else {
            (SCAN_INTERVAL_MS - elapsed).coerceAtLeast(0L)
        }
        workerHandler.postDelayed({
            frameProcessingScheduled = false
            processLatestFrame(reader)
        }, delay)
    }

    private fun processLatestFrame(reader: ImageReader) {
        val image = reader.acquireLatestImage() ?: return
        val now = SystemClock.elapsedRealtime()
        val reviewRequested = reviewAfterConvertRequested
        if (paused || processingFrame ||
            (!reviewRequested && now - lastFrameTime < SCAN_INTERVAL_MS)
        ) {
            image.close()
            return
        }

        processingFrame = true
        lastFrameTime = now
        reviewAfterConvertRequested = false
        processImage(image, reviewRequested)
    }

    private fun processImage(image: Image, isPostConversionReview: Boolean) {
        val plane = image.planes.firstOrNull()
        if (plane == null || plane.pixelStride <= 0) {
            image.close()
            processingFrame = false
            saveState("Screen image format was unavailable.", active = true, isPaused = false)
            return
        }

        val frameBitmap = try {
            val paddedWidth = plane.rowStride / plane.pixelStride
            if (paddedWidth < image.width) {
                throw IllegalArgumentException("Captured image row is shorter than its width.")
            }
            val paddedBitmap = Bitmap.createBitmap(
                paddedWidth,
                image.height,
                Bitmap.Config.ARGB_8888
            )
            try {
                paddedBitmap.copyPixelsFromBuffer(plane.buffer)
                if (paddedWidth == image.width) {
                    paddedBitmap
                } else {
                    Bitmap.createBitmap(paddedBitmap, 0, 0, image.width, image.height).also {
                        paddedBitmap.recycle()
                    }
                }
            } catch (error: IllegalArgumentException) {
                paddedBitmap.recycle()
                throw error
            }
        } catch (error: IllegalArgumentException) {
            image.close()
            processingFrame = false
            Log.e(TAG, "Could not convert captured pixels for text recognition.", error)
            saveState(
                "Captured screen pixels could not be read: ${error.message ?: "invalid image"}",
                active = true,
                isPaused = false
            )
            return
        }
        val inputImage = InputImage.fromBitmap(frameBitmap, 0)
        if (ScreenFrameQuality.isLikelyBlack(ScreenFrameQuality.sampleLuminance(frameBitmap))) {
            frameBitmap.recycle()
            image.close()
            processingFrame = false
            saveState(
                if (isPostConversionReview) {
                    "Post-conversion check is inconclusive: the captured screen is black or blank, so quest and upgrade availability cannot be checked."
                } else {
                    "The captured screen looks black or blank. No quest or upgrade conclusion can be made."
                },
                active = true,
                isPaused = false
            )
            return
        }

        textRecognizer.process(inputImage)
            .addOnSuccessListener { recognized ->
                val recognizedText = recognized.text.take(MAX_STORED_TEXT_LENGTH)
                if (recognizedText.isBlank()) {
                    saveState(
                        if (isPostConversionReview) {
                            "Post-conversion check is inconclusive: no readable game text is visible. Show the quest or upgrade view and scan again."
                        } else {
                            "No readable screen text was found. The screen may be blank or the text may be too small."
                        },
                        active = true,
                        isPaused = false
                    )
                    return@addOnSuccessListener
                }

                val insights = ScreenInsightAnalyzer.analyze(recognizedText)
                val storedQuestCandidates = ScreenInsightAnalyzer.mergeCandidates(
                    preferences.getString(PREF_QUEST_CANDIDATES, null),
                    insights.questCandidates
                )
                val storedUpgradeCandidates = ScreenInsightAnalyzer.mergeCandidates(
                    preferences.getString(PREF_UPGRADE_CANDIDATES, null),
                    insights.upgradeCandidates
                )
                val storedInsights = ScreenInsights(
                    questCandidates = storedQuestCandidates,
                    upgradeCandidates = storedUpgradeCandidates
                )
                val status = if (isPostConversionReview && insights.questCandidates.isEmpty() &&
                    insights.upgradeCandidates.isEmpty()
                ) {
                    "Post-conversion check is inconclusive: no quest or upgrade text is visible. Open those views and scan again."
                } else if (isPostConversionReview) {
                    "Possible post-conversion quest or upgrade text found. Verify it in game; no actions or purchases were made."
                } else {
                    "Screen scanned. Quest and upgrade candidates are saved locally."
                }
                preferences.edit()
                    .putString(PREF_LAST_SCAN_TEXT, recognizedText)
                    .putString(PREF_LAST_SCAN_REVIEW, storedInsights.asSummary())
                    .putString(PREF_QUEST_CANDIDATES, storedQuestCandidates.joinToString("\n"))
                    .putString(PREF_UPGRADE_CANDIDATES, storedUpgradeCandidates.joinToString("\n"))
                    .putLong(PREF_LAST_SCAN_TIME, System.currentTimeMillis())
                    .apply()
                saveState(status, active = true, isPaused = false)
            }
            .addOnFailureListener { error ->
                Log.e(TAG, "On-device text recognition failed.", error)
                saveState(
                    "Screen text recognition failed: ${error.localizedMessage ?: "unknown error"}",
                    active = true,
                    isPaused = false
                )
            }
            .addOnCompleteListener {
                frameBitmap.recycle()
                image.close()
                processingFrame = false
            }
    }

    @Suppress("DEPRECATION")
    private fun startForegroundForScreenCapture() {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    NOTIFICATION_CHANNEL_ID,
                    "Screen scanning",
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        }

        val notificationBuilder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Builder(this, NOTIFICATION_CHANNEL_ID)
        } else {
            Builder(this)
        }
        val notification = notificationBuilder.setContentTitle("Bee Swarm screen scan")
            .setContentText("On-device text recognition is active.")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun saveState(status: String, active: Boolean, isPaused: Boolean) {
        preferences.edit()
            .putString(PREF_STATUS, status)
            .putBoolean(PREF_ACTIVE, active)
            .putBoolean(PREF_PAUSED, isPaused)
            .apply()
    }

    override fun onDestroy() {
        imageReader?.setOnImageAvailableListener(null, null)
        virtualDisplay?.release()
        virtualDisplay = null
        imageReader?.close()
        imageReader = null
        projection?.let {
            it.unregisterCallback(projectionCallback)
            it.stop()
        }
        projection = null
        saveState(stopMessage, active = false, isPaused = false)
        if (textRecognizerDelegate.isInitialized()) textRecognizer.close()
        if (::workerThread.isInitialized) workerThread.quitSafely()
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    private fun getProjectionData(intent: Intent?): Intent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra(EXTRA_PROJECTION_DATA, Intent::class.java)
        } else {
            intent?.getParcelableExtra(EXTRA_PROJECTION_DATA)
        }

    companion object {
        const val PREFERENCES_NAME = "macro_preferences"
        const val PREF_ACTIVE = "screen_reader_active"
        const val PREF_PAUSED = "screen_reader_paused"
        const val PREF_STATUS = "screen_reader_status"
        const val PREF_LAST_SCAN_TEXT = "last_screen_scan_text"
        const val PREF_LAST_SCAN_REVIEW = "last_screen_scan_review"
        const val PREF_LAST_SCAN_TIME = "last_screen_scan_time"
        const val PREF_QUEST_CANDIDATES = "observed_quest_candidates"
        const val PREF_UPGRADE_CANDIDATES = "observed_upgrade_candidates"

        const val EXTRA_RESULT_CODE = "projection_result_code"
        const val EXTRA_PROJECTION_DATA = "projection_data"
        const val EXTRA_REVIEW_AFTER_START = "review_after_start"

        const val ACTION_PAUSE = "com.example.beeswarmaimacro.action.PAUSE_SCAN"
        const val ACTION_RESUME = "com.example.beeswarmaimacro.action.RESUME_SCAN"
        const val ACTION_STOP = "com.example.beeswarmaimacro.action.STOP_SCAN"
        const val ACTION_REVIEW_AFTER_CONVERT =
            "com.example.beeswarmaimacro.action.REVIEW_AFTER_CONVERT"

        private const val TAG = "ScreenReaderService"
        private const val NOTIFICATION_CHANNEL_ID = "screen_reader"
        private const val NOTIFICATION_ID = 101
        private const val SCAN_INTERVAL_MS = 4_000L
        private const val MAX_STORED_TEXT_LENGTH = 8_000
    }
}

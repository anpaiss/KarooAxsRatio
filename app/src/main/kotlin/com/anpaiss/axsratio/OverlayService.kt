package com.anpaiss.axsratio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.core.app.NotificationCompat
import io.hammerhead.karooext.KarooSystemService
import io.hammerhead.karooext.models.DataType
import io.hammerhead.karooext.models.OnStreamState
import io.hammerhead.karooext.models.RideState
import io.hammerhead.karooext.models.StreamState
import io.hammerhead.karooext.models.UserProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class OverlayService : Service() {

    private lateinit var karoo: KarooSystemService
    private lateinit var prefs: Prefs
    private val consumerIds = mutableListOf<String>()
    private var windowManager: WindowManager? = null

    private data class MetricView(
        val view: TextView,
        val background: GradientDrawable,
    )

    // All the state below is touched on the main thread only: the Karoo's consumers are called on Binder threads,
    // so each one hands its event to [scope] (Gemini, 6/12/2026)
    private val metricViews = mutableMapOf<Metric, MetricView>()
    private val lastValues  = mutableMapOf<Metric, Double?>()
    private var gpsLogged = false
    @Volatile private var hrZone: Int? = null
    @Volatile private var style = TileStyle.VIVID
    private var units = Units.METRIC

    // Visibili solo con registrazione attiva (o preview) e schermo acceso:
    // fuori corsa le overlay coprirebbero le schermate di sistema (impostazioni,
    // ricerca percorsi, ...), a schermo spento la schermata del battery save.
    @Volatile private var rideActive = false
    @Volatile private var previewActive = false
    @Volatile private var screenOn = true

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> screenOn = false
                Intent.ACTION_SCREEN_ON  -> screenOn = true
                else -> return
            }
            Log.i(TAG, "screenOn=$screenOn")
            applyVisibility()
        }
    }

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var previewJob: Job? = null
    private var karooConnected = false
    private var rebuildJob: Job? = null

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key.startsWith(Prefs.KEY_SLOT_PREFIX) || key == Prefs.KEY_TILE_STYLE) scheduleRebuild()
    }

    /** One rebuild for a change that writes several keys (a corner taken from another metric: two keys, two calls). */
    private fun scheduleRebuild() {
        rebuildJob?.cancel()
        rebuildJob = scope.launch { rebuild() }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "onCreate")
        prefs = Prefs(applicationContext)
        startInForeground()

        if (!Settings.canDrawOverlays(this)) {
            Log.w(TAG, "Overlay permission missing — stop service")
            stopSelf()
            return
        }

        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        screenOn = (getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive
        registerReceiver(screenReceiver, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        })
        karoo = KarooSystemService(applicationContext)
        karoo.connect { connected ->
            Log.i(TAG, "Karoo connected=$connected")
            scope.launch {
                karooConnected = connected
                if (connected) scheduleRebuild()
            }
        }
        prefs.sp.registerOnSharedPreferenceChangeListener(prefsListener)
    }

    private fun rebuild() {
        consumerIds.forEach { runCatching { karoo.removeConsumer(it) } }
        consumerIds.clear()
        metricViews.values.forEach { mv -> runCatching { windowManager?.removeView(mv.view) } }
        metricViews.clear()
        hrZone = null
        style  = prefs.tileStyle

        var hrPlaced = false
        for (metric in Metric.values()) {
            val slot = prefs.slotFor(metric)
            if (slot == Slot.OFF) continue
            addMetricView(metric, slot)
            if (karooConnected) subscribeMetric(metric)
            if (metric == Metric.HR) hrPlaced = true
        }
        if (hrPlaced && karooConnected) subscribeHrZone()
        if (karooConnected) { subscribeRideState(); subscribeUnits() }
    }

    private fun subscribeRideState() {
        consumerIds += karoo.addConsumer { state: RideState ->
            scope.launch {
                rideActive = state is RideState.Recording
                applyVisibility()
            }
        }
    }

    /** mph, °F and feet/miles for the riders who chose them on the Karoo. */
    private fun subscribeUnits() {
        consumerIds += karoo.addConsumer { p: UserProfile ->
            scope.launch {
                val u = Units(p.preferredUnit.distance == UserProfile.PreferredUnit.UnitType.IMPERIAL,
                    p.preferredUnit.temperature == UserProfile.PreferredUnit.UnitType.IMPERIAL)
                if (u != units) { units = u; metricViews.keys.forEach { render(it) } }
            }
        }
    }

    private fun shouldShow() = (rideActive || previewActive) && screenOn

    private fun applyVisibility() {
        val vis = if (shouldShow()) View.VISIBLE else View.GONE
        metricViews.values.forEach { mv -> mv.view.visibility = vis }
    }

    private fun addMetricView(metric: Metric, slot: Slot) {
        val wm = windowManager ?: return
        val colors = style.colorsFor(metric, null, null)
        val tv = TextView(this).apply {
            gravity = Gravity.CENTER
            textSize = metric.textSizeSp.toFloat()
            setTypeface(typeface, Typeface.BOLD)
            includeFontPadding = false
            text = metric.format(null, units)
            visibility = if (shouldShow()) View.VISIBLE else View.GONE
        }
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpF(6f)
        }
        tv.background = bg
        applyColors(tv, bg, colors)

        val params = WindowManager.LayoutParams(
            dpI(metric.widthDp),
            dpI(metric.heightDp),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = slot.gravityFlags
            val isTop = (slot.gravityFlags and Gravity.VERTICAL_GRAVITY_MASK) == Gravity.TOP
            // Left corners: start past the Karoo's radar bar on the left edge, as the popups do
            val isLeft = slot == Slot.TL || slot == Slot.BL
            x = if (isLeft) (resources.displayMetrics.widthPixels * RADAR_STRIP).toInt() else dpI(MARGIN_DP)
            y = dpI(if (isTop) MARGIN_DP + 2 else MARGIN_DP)
        }

        wm.addView(tv, params)
        metricViews[metric] = MetricView(tv, bg)
    }

    private fun subscribeMetric(metric: Metric) {
        consumerIds += karoo.addConsumer(
            OnStreamState.StartStreaming(metric.streamType), { _ -> }, {}
        ) { event: OnStreamState ->
            val dp = (event.state as? StreamState.Streaming)?.dataPoint
            val v = if (metric == Metric.GPS) dp?.values?.get(metric.field)  // the location's first value is the latitude
                    else dp?.let { it.values[metric.field] ?: it.singleValue }
            if (metric == Metric.GPS && !gpsLogged) { gpsLogged = dp != null; Log.i(TAG, "GPS state: ${event.state}") }
            scope.launch {
                // the preview's steps are on the tiles: a live value would flash over them
                if (previewActive) return@launch
                lastValues[metric] = v
                render(metric)
            }
        }
    }

    private fun subscribeHrZone() {
        consumerIds += karoo.addConsumer(
            OnStreamState.StartStreaming(DataType.Type.HR_ZONE), { _ -> }, {}
        ) { event: OnStreamState ->
            val z = (event.state as? StreamState.Streaming)?.dataPoint?.let { it.values[DataType.Field.HR_ZONE] ?: it.singleValue }?.roundToInt()
            scope.launch {
                if (previewActive) return@launch
                hrZone = z
                render(Metric.HR)
            }
        }
    }

    private fun render(metric: Metric) {
        val mv = metricViews[metric] ?: return
        val value  = lastValues[metric]
        mv.view.text = metric.format(value, units)
        applyColors(mv.view, mv.background, style.colorsFor(metric, value, hrZone))
    }

    /**
     * Applica sfondo, bordo, colore testo e ombra. L'ombra serve solo al testo
     * chiaro (bianco o colorato su fondo scuro) per la leggibilità in pieno
     * sole; sul testo nero peggiorerebbe la resa.
     */
    private fun applyColors(tv: TextView, bg: GradientDrawable, colors: TileColors) {
        bg.setColor(colors.bg)
        bg.setStroke(dpI(colors.borderWidthDp), colors.border)
        tv.setTextColor(colors.text)
        if (colors.text == 0xFF000000.toInt()) {
            tv.setShadowLayer(0f, 0f, 0f, 0)
        } else {
            tv.setShadowLayer(dpF(2f), 0f, dpF(1f), 0xB3000000.toInt())
        }
    }

    private fun startInForeground() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(CH_ID, "Ride HUD overlay", NotificationManager.IMPORTANCE_MIN)
            )
        }
        val n: Notification = NotificationCompat.Builder(this, CH_ID)
            .setContentTitle("Ride HUD")
            .setContentText("Overlay active")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, n)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PREVIEW      -> startPreview()
            ACTION_STOP_PREVIEW -> stopPreview()
        }
        return START_STICKY
    }

    private fun startPreview() {
        if (metricViews.isEmpty()) return
        previewJob?.cancel()
        previewActive = true
        applyVisibility()
        previewJob = scope.launch {
            for (i in 0 until PREVIEW_STEPS) {
                for (metric in metricViews.keys) {
                    lastValues[metric] = previewValueAt(metric, i)
                    if (metric == Metric.HR) hrZone = previewHrZoneAt(i)
                    render(metric)
                }
                delay(1000)
            }
            previewActive = false
            applyVisibility()
        }
    }

    private fun stopPreview() {
        previewJob?.cancel()
        previewJob = null
        previewActive = false
        applyVisibility()
        for (metric in metricViews.keys) {
            lastValues[metric] = null
            if (metric == Metric.HR) hrZone = null
            render(metric)
        }
    }

    private fun previewValueAt(metric: Metric, i: Int): Double = when (metric) {
        Metric.GEAR      -> (i + 1).toDouble()
        Metric.HR        -> PREVIEW_HR[i]
        Metric.POWER     -> PREVIEW_POWER[i]
        Metric.CADENCE   -> PREVIEW_CADENCE[i]
        Metric.SPEED     -> PREVIEW_SPEED_KMH[i] / 3.6  // formatter expects m/s
        Metric.GRADE     -> PREVIEW_GRADE[i]
        Metric.TEMP      -> PREVIEW_TEMP[i]
        Metric.DIST_TURN -> PREVIEW_DIST_TURN[i]
        Metric.GPS       -> PREVIEW_GPS[i]
    }

    private fun previewHrZoneAt(i: Int): Int = when {
        PREVIEW_HR[i] < 100 -> 1
        PREVIEW_HR[i] < 130 -> 2
        PREVIEW_HR[i] < 150 -> 3
        PREVIEW_HR[i] < 170 -> 4
        else                -> 5
    }

    override fun onDestroy() {
        Log.i(TAG, "onDestroy")
        previewJob?.cancel()
        runCatching { unregisterReceiver(screenReceiver) }
        runCatching { prefs.sp.unregisterOnSharedPreferenceChangeListener(prefsListener) }
        scope.cancel()
        // karoo is not set when the service stopped at once for the missing overlay permission
        if (::karoo.isInitialized) {
            consumerIds.forEach { runCatching { karoo.removeConsumer(it) } }
            runCatching { karoo.disconnect() }
        }
        consumerIds.clear()
        metricViews.values.forEach { mv -> runCatching { windowManager?.removeView(mv.view) } }
        metricViews.clear()
        windowManager = null
        super.onDestroy()
    }

    private fun dpF(v: Float): Float = v * resources.displayMetrics.density
    private fun dpI(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    companion object {
        private const val TAG       = "AxsRatio"
        private const val CH_ID     = "axs_ratio_overlay"
        private const val NOTIF_ID  = 1
        private const val MARGIN_DP = 2
        /** Width kept free on the left for the radar bar: the same 12 % the popups of the other extensions leave. */
        private const val RADAR_STRIP = 0.12f

        const val ACTION_PREVIEW      = "com.anpaiss.axsratio.PREVIEW"
        const val ACTION_STOP_PREVIEW = "com.anpaiss.axsratio.STOP_PREVIEW"

        private const val PREVIEW_STEPS = 12
        private val PREVIEW_HR        = doubleArrayOf( 60.0,  80.0, 100.0, 120.0, 140.0, 155.0, 165.0, 175.0, 160.0, 140.0, 110.0,  90.0)
        private val PREVIEW_POWER     = doubleArrayOf( 50.0, 100.0, 150.0, 200.0, 250.0, 300.0, 350.0, 400.0, 350.0, 300.0, 250.0, 200.0)
        private val PREVIEW_CADENCE   = doubleArrayOf( 60.0,  70.0,  80.0,  85.0,  90.0,  95.0, 100.0, 105.0, 100.0,  95.0,  90.0,  85.0)
        private val PREVIEW_SPEED_KMH = doubleArrayOf( 10.0,  15.0,  20.0,  25.0,  30.0,  35.0,  40.0,  45.0,  40.0,  35.0,  30.0,  25.0)
        private val PREVIEW_GRADE     = doubleArrayOf(-10.0,  -8.0,  -5.0,  -2.0,   0.0,   2.0,   5.0,   8.0,  10.0,   7.0,   3.0,  -3.0)
        private val PREVIEW_TEMP      = doubleArrayOf(  0.0,   5.0,  10.0,  15.0,  18.0,  20.0,  22.0,  25.0,  28.0,  30.0,  22.0,  15.0)
        private val PREVIEW_DIST_TURN = doubleArrayOf(  5.0,  25.0,  80.0, 150.0, 300.0, 500.0, 800.0,1200.0,2500.0,5000.0, 800.0, 200.0)
        private val PREVIEW_GPS       = doubleArrayOf(  3.0,   4.0,   5.0,   8.0,  12.0,  20.0,  35.0,  15.0,   9.0,   6.0,   4.0,   3.0)

        fun start(ctx: Context) {
            val intent = Intent(ctx, OverlayService::class.java)
            // Android 12+ may refuse a foreground service started from the background (boot, update)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.startForegroundService(intent) else ctx.startService(intent)
            }.onFailure { Log.w(TAG, "Overlay service not started: $it") }
        }

        fun stop(ctx: Context) {
            ctx.stopService(Intent(ctx, OverlayService::class.java))
        }

        fun preview(ctx: Context) {
            ctx.startService(Intent(ctx, OverlayService::class.java).setAction(ACTION_PREVIEW))
        }

        fun stopPreview(ctx: Context) {
            ctx.startService(Intent(ctx, OverlayService::class.java).setAction(ACTION_STOP_PREVIEW))
        }
    }
}

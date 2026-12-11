package com.anpaiss.axsratio

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs
    private lateinit var statusText: TextView
    private lateinit var permissionBtn: Button
    private lateinit var toggleBtn: Button
    private lateinit var previewBtn: Button

    private val spinners = mutableMapOf<Metric, Spinner>()
    private val slotValues = Slot.values()
    private val slotLabels = slotValues.map { it.label }

    private lateinit var styleSpinner: Spinner
    private val styleValues = TileStyle.values()
    private val styleLabels = styleValues.map { it.label }

    private var previewing = false
    private val previewAutoStop = Runnable {
        previewing = false
        refresh()
    }

    private var suppressSpinnerCallbacks = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs         = Prefs(this)
        statusText    = findViewById(R.id.tv_status)
        permissionBtn = findViewById(R.id.btn_permission)
        toggleBtn     = findViewById(R.id.btn_toggle)
        previewBtn    = findViewById(R.id.btn_preview)

        bindStyleSpinner()
        bindSpinner(Metric.GEAR,    R.id.sp_gear)
        bindSpinner(Metric.HR,      R.id.sp_hr)
        bindSpinner(Metric.POWER,   R.id.sp_power)
        bindSpinner(Metric.CADENCE, R.id.sp_cadence)
        bindSpinner(Metric.SPEED,   R.id.sp_speed)
        bindSpinner(Metric.GRADE,     R.id.sp_grade)
        bindSpinner(Metric.TEMP,      R.id.sp_temp)
        bindSpinner(Metric.DIST_TURN, R.id.sp_dist_turn)
        bindSpinner(Metric.GPS,       R.id.sp_gps)

        permissionBtn.setOnClickListener {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName"),
                )
            )
        }

        toggleBtn.setOnClickListener {
            if (prefs.enabled) {
                prefs.enabled = false
                OverlayService.stop(this)
                endPreview()   // the service is gone: no preview left to stop
            } else {
                prefs.enabled = true
                OverlayService.start(this)
            }
            refresh()
        }

        previewBtn.setOnClickListener {
            if (previewing) {
                OverlayService.stopPreview(this)
                previewBtn.removeCallbacks(previewAutoStop)
                previewing = false
            } else {
                OverlayService.preview(this)
                previewing = true
                previewBtn.postDelayed(previewAutoStop, 12_500L)
            }
            refresh()
        }
    }

    private fun bindStyleSpinner() {
        styleSpinner = findViewById(R.id.sp_style)
        styleSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, styleLabels)
        styleSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (suppressSpinnerCallbacks) return
                val newStyle = styleValues[position]
                if (prefs.tileStyle == newStyle) return
                prefs.tileStyle = newStyle  // l'OverlayService si ricostruisce via prefs listener
                // Durante la preview il cambio stile la fa ripartire da capo:
                // senza, il ciclo da 12s scade mentre si confrontano gli stili.
                if (previewing) {
                    OverlayService.preview(this@MainActivity)
                    previewBtn.removeCallbacks(previewAutoStop)
                    previewBtn.postDelayed(previewAutoStop, 12_500L)
                }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun bindSpinner(metric: Metric, viewId: Int) {
        val sp = findViewById<Spinner>(viewId)
        sp.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, slotLabels)
        sp.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (suppressSpinnerCallbacks) return
                val newSlot = slotValues[position]
                if (prefs.slotFor(metric) == newSlot) return
                prefs.setSlotFor(metric, newSlot)
                if (Metric.values().none { prefs.slotFor(it) != Slot.OFF }) endPreview()
                refreshSpinners()
                refresh()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
        spinners[metric] = sp
    }

    private fun endPreview() {
        previewBtn.removeCallbacks(previewAutoStop)
        previewing = false
    }

    override fun onDestroy() {
        previewBtn.removeCallbacks(previewAutoStop)
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        // Riavvia il servizio se abilitato: dopo un update dell'APK il processo
        // viene ucciso e il servizio non riparte da solo fino al reboot.
        if (prefs.enabled && Settings.canDrawOverlays(this)) {
            OverlayService.start(this)
        }
        refreshSpinners()
        refresh()
    }

    private fun refreshSpinners() {
        suppressSpinnerCallbacks = true
        for ((metric, sp) in spinners) {
            val ord = prefs.slotFor(metric).ordinal
            if (sp.selectedItemPosition != ord) sp.setSelection(ord, false)
        }
        val styleOrd = prefs.tileStyle.ordinal
        if (styleSpinner.selectedItemPosition != styleOrd) styleSpinner.setSelection(styleOrd, false)
        suppressSpinnerCallbacks = false
    }

    private fun refresh() {
        val canDraw = Settings.canDrawOverlays(this)
        permissionBtn.isEnabled = !canDraw
        permissionBtn.text = if (canDraw) "Overlay permission: OK" else "Grant overlay permission"

        toggleBtn.isEnabled = canDraw
        toggleBtn.text = if (prefs.enabled) "Disable overlay" else "Enable overlay"

        val anyPlaced = Metric.values().any { prefs.slotFor(it) != Slot.OFF }
        previewBtn.isEnabled = canDraw && prefs.enabled && anyPlaced
        previewBtn.text = if (previewing) "Stop preview" else "Preview"

        statusText.text = when {
            !canDraw       -> "1) Grant permission to draw over other apps."
            !prefs.enabled -> "2) Enable the overlay, then place metrics in the corners below."
            previewing     -> "Previewing all active metrics. Move this app to background."
            else           -> "Overlay active. Picking the same corner for two metrics moves the previous one to Off."
        }
    }
}

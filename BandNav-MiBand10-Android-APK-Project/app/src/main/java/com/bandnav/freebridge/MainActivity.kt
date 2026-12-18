package com.bandnav.freebridge

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.TextUtils
import android.view.ViewGroup
import android.webkit.GeolocationPermissions
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    companion object {
        const val BANDNAV_WEB_URL = "https://ais-dev-deinswd74oc2kyzb57yukp-280215565593.asia-southeast1.run.app"
    }

    private lateinit var statusText: TextView
    private lateinit var webView: WebView

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            refreshStatus()
            startBleBridgeService()
        }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#090B0E"))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // Compact native ColorOS 15 bridge control bar
        val controlBar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#11151C"))
            setPadding(36, 44, 36, 28)
        }

        val titleView = TextView(this).apply {
            text = "BandNav Mi Band 10 · Cầu nối G-Maps miễn phí"
            setTextColor(Color.WHITE)
            textSize = 15f
        }

        statusText = TextView(this).apply {
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 12f
            setPadding(0, 8, 0, 16)
        }

        val buttonRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        val btnPerms = Button(this).apply {
            text = "1. Quyền BLE"
            isAllCaps = false
            setOnClickListener { requestAllPermissions() }
        }

        val btnNotif = Button(this).apply {
            text = "2. Đọc G-Maps"
            isAllCaps = false
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        }

        val btnBattery = Button(this).apply {
            text = "3. Pin Oppo"
            isAllCaps = false
            setOnClickListener { requestBatteryExemption() }
        }

        val btnConnect = Button(this).apply {
            text = "Kết nối Band 10"
            isAllCaps = false
            setOnClickListener { connectBondedMiBand() }
        }

        buttonRow.addView(btnPerms)
        buttonRow.addView(btnNotif)
        buttonRow.addView(btnBattery)
        buttonRow.addView(btnConnect)

        controlBar.addView(titleView)
        controlBar.addView(statusText)
        controlBar.addView(buttonRow)

        webView = WebView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            setBackgroundColor(Color.parseColor("#090B0E"))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.setGeolocationEnabled(true)
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            webViewClient = WebViewClient()
            webChromeClient = object : WebChromeClient() {
                override fun onGeolocationPermissionsShowPrompt(
                    origin: String?,
                    callback: GeolocationPermissions.Callback?
                ) {
                    callback?.invoke(origin, true, false)
                }
            }
            loadUrl(BANDNAV_WEB_URL)
        }

        root.addView(controlBar)
        root.addView(webView)
        setContentView(root)

        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun requestAllPermissions() {
        val perms = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            perms.add(Manifest.permission.BLUETOOTH_SCAN)
            perms.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissionLauncher.launch(perms.toTypedArray())
    }

    @SuppressLint("BatteryLife")
    private fun requestBatteryExemption() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (!pm.isIgnoringBatteryOptimizations(packageName)) {
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        } else {
            Toast.makeText(this, "Oppo Find X8 đã cho phép chạy nền không giới hạn.", Toast.LENGTH_SHORT).show()
        }
    }

    @SuppressLint("MissingPermission")
    private fun connectBondedMiBand() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT)
            != PackageManager.PERMISSION_GRANTED
        ) {
            requestAllPermissions()
            return
        }

        val btManager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val bonded = btManager.adapter?.bondedDevices.orEmpty()
        val band = bonded.firstOrNull { device ->
            val name = device.name?.lowercase().orEmpty()
            name.contains("band") || name.contains("xiaomi") || name.contains("mi smart")
        }

        if (band == null) {
            Toast.makeText(
                this,
                "Hãy ghép nối Mi Band 10 trong Mi Fitness trước, sau đó chạm lại nút này.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val intent = Intent(this, MiBandBleService::class.java).apply {
            action = MiBandBleService.ACTION_CONNECT
            putExtra(MiBandBleService.EXTRA_MAC_ADDRESS, band.address)
            putExtra(MiBandBleService.EXTRA_DEVICE_NAME, band.name ?: "Xiaomi Smart Band 10")
        }
        ContextCompat.startForegroundService(this, intent)
        Toast.makeText(this, "Đang đồng bộ BLE với ${band.name}...", Toast.LENGTH_SHORT).show()
        refreshStatus()
    }

    private fun startBleBridgeService() {
        val intent = Intent(this, MiBandBleService::class.java)
        ContextCompat.startForegroundService(this, intent)
    }

    private fun isNotificationListenerEnabled(): Boolean {
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
        if (TextUtils.isEmpty(flat)) return false
        val target = ComponentName(this, GoogleMapsNotificationListener::class.java).flattenToString()
        return flat.split(":").any { it.equals(target, ignoreCase = true) }
    }

    private fun refreshStatus() {
        val notifReady = isNotificationListenerEnabled()
        val bleReady = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else true

        val connectedName = MiBandBleService.connectedDeviceName ?: "Chưa kết nối"
        statusText.text =
            "Đọc G-Maps: ${if (notifReady) "Đã bật" else "Chưa bật"} · Quyền BLE: ${if (bleReady) "OK" else "Thiếu"} · Mi Band: $connectedName"
    }
}

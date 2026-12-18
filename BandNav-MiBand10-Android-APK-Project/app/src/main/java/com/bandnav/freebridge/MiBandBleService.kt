package com.bandnav.freebridge

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import java.util.UUID

class MiBandBleService : Service() {

    companion object {
        const val CHANNEL_ID = "bandnav_ble_channel"
        const val ACTION_CONNECT = "com.bandnav.ACTION_CONNECT"
        const val ACTION_PUSH_NAV = "com.bandnav.ACTION_PUSH_NAV"
        const val EXTRA_MAC_ADDRESS = "extra_mac"
        const val EXTRA_DEVICE_NAME = "extra_device_name"
        const val EXTRA_NAV_TEXT = "extra_nav_text"
        const val EXTRA_VIBRATE_LEVEL = "extra_vibrate_level"

        val ANS_SERVICE_UUID: UUID = UUID.fromString("00001811-0000-1000-8000-00805f9b34fb")
        val NEW_ALERT_CHAR_UUID: UUID = UUID.fromString("00002a46-0000-1000-8000-00805f9b34fb")
        val IMM_ALERT_SERVICE_UUID: UUID = UUID.fromString("00001802-0000-1000-8000-00805f9b34fb")
        val ALERT_LEVEL_CHAR_UUID: UUID = UUID.fromString("00002a06-0000-1000-8000-00805f9b34fb")

        @Volatile
        var connectedDeviceName: String? = null
    }

    private var activeGatt: BluetoothGatt? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(1010, buildForegroundNotification("Sẵn sàng đồng bộ Google Maps -> Mi Band 10"))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CONNECT -> {
                val mac = intent.getStringExtra(EXTRA_MAC_ADDRESS)
                val name = intent.getStringExtra(EXTRA_DEVICE_NAME) ?: "Xiaomi Smart Band 10"
                if (!mac.isNullOrBlank()) {
                    connectToDevice(mac, name)
                }
            }
            ACTION_PUSH_NAV -> {
                val text = intent.getStringExtra(EXTRA_NAV_TEXT).orEmpty()
                val vibrate = intent.getIntExtra(EXTRA_VIBRATE_LEVEL, 0)
                if (text.isNotBlank()) {
                    pushAlertToMiBand(text, vibrate)
                }
            }
        }
        return START_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun connectToDevice(macAddress: String, deviceName: String) {
        val btManager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val device = btManager.adapter?.getRemoteDevice(macAddress) ?: return

        activeGatt?.close()
        activeGatt = device.connectGatt(this, true, object : BluetoothGattCallback() {
            override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    connectedDeviceName = deviceName
                    updateForegroundNotification("Đã kết nối BLE: $deviceName")
                    gatt.discoverServices()
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    connectedDeviceName = null
                    updateForegroundNotification("Đang chờ kết nối lại $deviceName...")
                }
            }
        })
    }

    @SuppressLint("MissingPermission")
    private fun pushAlertToMiBand(message: String, vibrateLevel: Int) {
        val gatt = activeGatt ?: return
        val ansService = gatt.getService(ANS_SERVICE_UUID)
        val alertChar = ansService?.getCharacteristic(NEW_ALERT_CHAR_UUID)
        if (alertChar != null) {
            val cleanBytes = message.take(48).toByteArray(Charsets.UTF_8)
            val payload = ByteArray(2 + cleanBytes.size)
            payload[0] = 0x05 // Category: SMS / Navigation Alert
            payload[1] = 0x01 // Alert count
            System.arraycopy(cleanBytes, 0, payload, 2, cleanBytes.size)
            writeCharacteristicCompat(gatt, alertChar, payload)
        }

        if (vibrateLevel > 0) {
            val immChar = gatt.getService(IMM_ALERT_SERVICE_UUID)
                ?.getCharacteristic(ALERT_LEVEL_CHAR_UUID)
            if (immChar != null) {
                val levelByte = if (vibrateLevel >= 2) 0x02.toByte() else 0x01.toByte()
                writeCharacteristicCompat(gatt, immChar, byteArrayOf(levelByte))
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun writeCharacteristicCompat(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        value: ByteArray
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeCharacteristic(
                characteristic,
                value,
                BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            )
        } else {
            @Suppress("DEPRECATION")
            characteristic.value = value
            @Suppress("DEPRECATION")
            gatt.writeCharacteristic(characteristic)
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Đồng bộ chỉ đường Mi Band 10",
            NotificationManager.IMPORTANCE_LOW
        )
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    private fun buildForegroundNotification(content: String): Notification {
        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("BandNav Mi Band 10")
            .setContentText(content)
            .setSmallIcon(android.R.drawable.ic_dialog_map)
            .setOngoing(true)
            .build()
    }

    private fun updateForegroundNotification(content: String) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(1010, buildForegroundNotification(content))
    }

    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("MissingPermission")
    override fun onDestroy() {
        activeGatt?.close()
        connectedDeviceName = null
        super.onDestroy()
    }
}

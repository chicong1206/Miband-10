package com.bandnav.freebridge

import android.app.Notification
import android.content.Intent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.content.ContextCompat
import java.text.Normalizer

class GoogleMapsNotificationListener : NotificationListenerService() {

    companion object {
        const val GOOGLE_MAPS_PACKAGE = "com.google.android.apps.maps"
        const val STRIP_VIETNAMESE_DEFAULT = true
    }

    private var lastSignature: String = ""

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName != GOOGLE_MAPS_PACKAGE) return
        val extras = sbn.notification.extras ?: return

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        if (title.isEmpty() && text.isEmpty()) return

        val rawCombined = buildString {
            append(title)
            if (text.isNotEmpty()) {
                if (isNotEmpty()) append(" · ")
                append(text)
            }
            if (subText.isNotEmpty()) {
                append(" (")
                append(subText)
                append(")")
            }
        }

        if (rawCombined == lastSignature) return
        lastSignature = rawCombined

        val formatted = if (STRIP_VIETNAMESE_DEFAULT) stripVietnamese(rawCombined) else rawCombined
        val vibrateLevel = computeHapticLevel(rawCombined)

        val pushIntent = Intent(this, MiBandBleService::class.java).apply {
            action = MiBandBleService.ACTION_PUSH_NAV
            putExtra(MiBandBleService.EXTRA_NAV_TEXT, formatted)
            putExtra(MiBandBleService.EXTRA_VIBRATE_LEVEL, vibrateLevel)
        }
        ContextCompat.startForegroundService(this, pushIntent)
    }

    private fun computeHapticLevel(text: String): Int {
        val lower = stripVietnamese(text).lowercase()
        if (lower.contains("den noi") || lower.contains("arrived")) return 2
        val meterMatch = Regex("(\\d+)\\s*m(?![a-zA-Z])").find(lower)
        val meters = meterMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
        return when {
            meters != null && meters <= 60 -> 2
            meters != null && meters <= 200 -> 1
            else -> 0
        }
    }

    private fun stripVietnamese(input: String): String {
        val normalized = Normalizer.normalize(input, Normalizer.Form.NFD)
        return normalized
            .replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")
            .replace('đ', 'd')
            .replace('Đ', 'D')
    }
}

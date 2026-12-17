package com.aidetect.hud

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import android.os.Build
import android.telephony.PhoneStateListener
import android.telephony.SignalStrength
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat

/**
 * Reads ordinary Android radio telemetry only. This is not CSI or human-presence sensing.
 * Wi-Fi RSSI/frequency and cellular radio type/signal are reported independently.
 */
class RadioSignalMonitor(
    context: Context,
    private val onUpdate: (String) -> Unit
) {
    private val appContext = context.applicationContext
    @Suppress("DEPRECATION")
    private val wifi = appContext.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private val telephony = appContext.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
    private var cellularDbm: Int? = null

    @Suppress("DEPRECATION")
    private val listener = object : PhoneStateListener() {
        override fun onSignalStrengthsChanged(signalStrength: SignalStrength) {
            super.onSignalStrengthsChanged(signalStrength)
            cellularDbm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                signalStrength.cellSignalStrengths.firstOrNull()?.dbm?.takeIf { it < 0 }
            } else null
            publish()
        }
    }

    @Suppress("DEPRECATION")
    fun start() {
        if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED) {
            runCatching { telephony.listen(listener, PhoneStateListener.LISTEN_SIGNAL_STRENGTHS) }
        }
        publish()
    }

    @Suppress("DEPRECATION")
    fun stop() {
        runCatching { telephony.listen(listener, PhoneStateListener.LISTEN_NONE) }
    }

    @Suppress("DEPRECATION")
    fun publish() {
        val wifiInfo = runCatching { wifi.connectionInfo }.getOrNull()
        val wifiLine = if (wifiInfo != null && wifiInfo.networkId != -1) {
            val band = when {
                wifiInfo.frequency in 2400..2500 -> "2.4 GHz"
                wifiInfo.frequency in 4900..5900 -> "5 GHz"
                wifiInfo.frequency in 5925..7125 -> "6 GHz"
                else -> "Wi-Fi band unknown"
            }
            "Wi-Fi $band  RSSI ${wifiInfo.rssi} dBm"
        } else "Wi-Fi not connected"

        val hasPhonePermission = ContextCompat.checkSelfPermission(
            appContext, Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
        val cellularLine = if (hasPhonePermission) {
            val type = runCatching { telephony.dataNetworkType }.getOrDefault(TelephonyManager.NETWORK_TYPE_UNKNOWN)
            val label = when (type) {
                TelephonyManager.NETWORK_TYPE_LTE -> "4G LTE"
                TelephonyManager.NETWORK_TYPE_NR -> "5G NR"
                TelephonyManager.NETWORK_TYPE_UMTS,
                TelephonyManager.NETWORK_TYPE_HSPA,
                TelephonyManager.NETWORK_TYPE_HSPAP -> "3G"
                TelephonyManager.NETWORK_TYPE_GSM,
                TelephonyManager.NETWORK_TYPE_EDGE,
                TelephonyManager.NETWORK_TYPE_GPRS -> "2G"
                else -> "Cellular network unknown"
            }
            "$label  " + (cellularDbm?.let { "$it dBm" } ?: "signal unavailable")
        } else "Cellular details permission not granted"

        onUpdate("$wifiLine\n$cellularLine")
    }
}

package com.zenzeros.kimon.service.sleep

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.android.gms.location.ActivityRecognition
import com.google.android.gms.location.SleepSegmentRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SleepMonitorManager(
    private val context: Context,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {

    companion object {
        private const val TAG = "SleepMonitorManager"
        private const val SLEEP_REQUEST_CODE = 4040
    }

    fun hasPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACTIVITY_RECOGNITION
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun getSleepPendingIntent(): PendingIntent {
        val intent = Intent(context, SleepReceiver::class.java)
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        return PendingIntent.getBroadcast(context, SLEEP_REQUEST_CODE, intent, flags)
    }

    // requestSleepSegmentUpdates is guarded by the hasPermission() check below.
    @android.annotation.SuppressLint("MissingPermission")
    fun startSleepMonitoring(onSuccess: () -> Unit = {}, onFailure: (Exception) -> Unit = {}) {
        scope.launch {
            try {
                if (!hasPermission()) {
                    val err = SecurityException("Missing ACTIVITY_RECOGNITION permission")
                    Log.e(TAG, "[SleepMonitorManager] Cannot start Google Sleep API: $err")
                    withContext(Dispatchers.Main) { onFailure(err) }
                    return@launch
                }

                Log.i(TAG, "[SleepMonitorManager] Registering Google Play Services Sleep API updates (segments only)...")
                // SEGMENT_EVENTS_ONLY avoids waking the app every 10 minutes for unused SleepClassifyEvent
                // broadcasts (~144 wakeups/day saved) while still delivering morning SleepSegmentEvents.
                val request = SleepSegmentRequest(SleepSegmentRequest.SEGMENT_EVENTS_ONLY)
                val pendingIntent = getSleepPendingIntent()
                val client = ActivityRecognition.getClient(context)

                client.requestSleepSegmentUpdates(pendingIntent, request)
                    .addOnSuccessListener {
                        Log.i(TAG, "[SleepMonitorManager] Google Play Services Sleep API successfully registered!")
                        onSuccess()
                    }
                    .addOnFailureListener { e ->
                        Log.e(TAG, "[SleepMonitorManager] Failed to register Google Play Services Sleep API", e)
                        onFailure(e)
                    }
            } catch (e: Exception) {
                Log.e(TAG, "[SleepMonitorManager] Error starting sleep monitoring", e)
                withContext(Dispatchers.Main) { onFailure(e) }
            }
        }
    }

    fun stopSleepMonitoring(onSuccess: () -> Unit = {}, onFailure: (Exception) -> Unit = {}) {
        scope.launch {
            try {
                Log.i(TAG, "[SleepMonitorManager] Removing Google Play Services Sleep API updates...")
                val pendingIntent = getSleepPendingIntent()
                val client = ActivityRecognition.getClient(context)

                client.removeSleepSegmentUpdates(pendingIntent)
                    .addOnSuccessListener {
                        Log.i(TAG, "[SleepMonitorManager] Google Sleep API updates successfully removed.")
                        onSuccess()
                    }
                    .addOnFailureListener { e ->
                        Log.e(TAG, "[SleepMonitorManager] Error unregistering Google Sleep API", e)
                        onFailure(e)
                    }
            } catch (e: Exception) {
                Log.e(TAG, "[SleepMonitorManager] Error stopping sleep monitoring", e)
                withContext(Dispatchers.Main) { onFailure(e) }
            }
        }
    }
}


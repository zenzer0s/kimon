package com.zenzeros.kimon.service.sleep

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.android.gms.location.SleepClassifyEvent
import com.google.android.gms.location.SleepSegmentEvent
import com.zenzeros.kimon.KimonApplication
import com.zenzeros.kimon.data.local.entity.SleepClassifyEntity
import com.zenzeros.kimon.data.local.entity.SleepSessionEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SleepReceiver : BroadcastReceiver() {

    companion object {
        const val TAG = "SleepReceiver"
        private const val LOOKAROUND_BEFORE_MS = 60L * 60L * 1000L
        private const val LOOKAROUND_AFTER_MS = 5L * 60L * 60L * 1000L
    }

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent == null) return
        val appContext = context.applicationContext as? KimonApplication ?: return
        val pendingResult = goAsync()

        appContext.applicationScope.launch {
            try {
                // 1. Buffer SleepClassifyEvent samples locally (fast SQLite write, zero notifications)
                if (SleepClassifyEvent.hasEvents(intent)) {
                    val classifyEvents = SleepClassifyEvent.extractEvents(intent)
                    if (classifyEvents.isNotEmpty()) {
                        val entities = classifyEvents.map { ev ->
                            SleepClassifyEntity(
                                timestampEpochMs = ev.timestampMillis,
                                confidence = ev.confidence,
                                motion = ev.motion,
                                light = ev.light
                            )
                        }
                        appContext.sleepRepository.recordClassifySamples(entities)
                        Log.d(
                            TAG,
                            "[SleepClassify] Buffered ${entities.size} sample(s), latest conf=${entities.last().confidence}%"
                        )
                    }
                }

                // 2. Handle Google Play Services Sleep Segment Events (morning summary)
                if (SleepSegmentEvent.hasEvents(intent)) {
                    val segmentEvents = SleepSegmentEvent.extractEvents(intent)
                    Log.i(TAG, "[SleepReceiver] Extracted ${segmentEvents.size} SleepSegmentEvent(s)")

                    val settings = appContext.userSettingsRepository
                    val schedule = SleepFusionEngine.SleepScheduleWindow(
                        bedtimeHour = settings.targetBedtimeHour.first(),
                        bedtimeMinute = settings.targetBedtimeMinute.first(),
                        wakeHour = settings.targetWakeHour.first(),
                        wakeMinute = settings.targetWakeMinute.first(),
                        goalMinutes = settings.sleepGoalMinutes.first()
                    )
                    val usageEnabled = settings.sleepUsageFallbackEnabled.first() &&
                        UsageStatsSleepDetector.hasUsageAccessPermission(appContext)

                    for (event in segmentEvents) {
                        val startTime = event.startTimeMillis
                        val endTime = event.endTimeMillis
                        val status = event.status
                        val rawDurationMinutes = ((endTime - startTime) / 60_000L).coerceAtLeast(0L)

                        Log.i(
                            TAG,
                            "[SleepSegment] Start: $startTime, End: $endTime (${rawDurationMinutes}m), Status: $status"
                        )

                        if (status != SleepSegmentEvent.STATUS_SUCCESSFUL &&
                            status != SleepSegmentEvent.STATUS_MISSING_DATA
                        ) {
                            Log.w(TAG, "[SleepSegment] Skipping unconfirmed sleep segment status: $status")
                            continue
                        }
                        if (rawDurationMinutes < 30 || rawDurationMinutes > 960) {
                            Log.w(TAG, "[SleepSegment] Skipping unrealistic duration: ${rawDurationMinutes}m")
                            continue
                        }
                        if (startTime >= endTime || endTime > System.currentTimeMillis() + 60_000L) {
                            Log.w(TAG, "[SleepSegment] Skipping invalid timestamps start=$startTime end=$endTime")
                            continue
                        }

                        val nowMs = System.currentTimeMillis()
                        val zone = java.time.ZoneId.systemDefault()
                        val wakeDate = java.time.Instant.ofEpochMilli(endTime).atZone(zone).toLocalDate()
                        val hmmWindowStart = wakeDate.minusDays(1).atTime(18, 0).atZone(zone).toInstant().toEpochMilli()
                        val queryStartMs = minOf(startTime - LOOKAROUND_BEFORE_MS, hmmWindowStart)
                        val queryEndMs = minOf(nowMs, maxOf(endTime + LOOKAROUND_AFTER_MS, wakeDate.atTime(15, 0).atZone(zone).toInstant().toEpochMilli()))

                        val screenEvents = if (usageEnabled) {
                            UsageStatsSleepDetector.queryScreenEvents(
                                context = appContext,
                                startMs = queryStartMs,
                                endMs = queryEndMs
                            )
                        } else {
                            emptyList()
                        }

                        val classifySamples = appContext.sleepRepository
                            .getClassifySamplesInRange(queryStartMs, queryEndMs)
                            .map {
                                SleepFusionEngine.ClassifySample(
                                    timestampMs = it.timestampEpochMs,
                                    confidence = it.confidence,
                                    motion = it.motion,
                                    light = it.light
                                )
                            }

                        val recentMidpoints = appContext.sleepRepository.readRecentSleepMidpoints(zone)
                        val hmmCandidate = if (classifySamples.size >= 6) {
                            SleepHmmEngine.detectSleep(
                                targetWakeDate = wakeDate,
                                classifySamples = classifySamples,
                                screenEvents = screenEvents,
                                schedule = schedule,
                                nowMs = nowMs,
                                zone = zone,
                                recentMidpointsMinutes = recentMidpoints
                            )
                        } else {
                            null
                        }

                        val candidate = hmmCandidate ?: SleepFusionEngine.refineSegmentWithSignals(
                            rawStartMs = startTime,
                            rawEndMs = endTime,
                            status = status,
                            screenEvents = screenEvents,
                            classifySamples = classifySamples,
                            schedule = schedule
                        ) ?: continue

                        val session = SleepSessionEntity(
                            startTimeEpochMs = candidate.startTimeEpochMs,
                            endTimeEpochMs = candidate.endTimeEpochMs,
                            durationMinutes = candidate.durationMinutes,
                            qualityScore = candidate.qualityScore,
                            status = candidate.status,
                            source = candidate.source,
                            dateString = candidate.dateString,
                            notes = candidate.notes
                        )

                        val id = appContext.sleepRepository.recordSession(session, sendNotification = true)
                        Log.i(
                            TAG,
                            "[SleepReceiver] Saved SleepSession (ID=$id, Source=${session.source}, Duration=${session.durationMinutes}m, Quality=${session.qualityScore}%)"
                        )
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "[SleepReceiver] Error handling broadcast in SleepReceiver", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

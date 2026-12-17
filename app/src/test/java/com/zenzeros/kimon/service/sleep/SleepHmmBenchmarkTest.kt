package com.zenzeros.kimon.service.sleep

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

class SleepHmmBenchmarkTest {

    @Serializable
    private data class RawSample(val t: Long, val c: Int, val m: Int, val l: Int)

    @Serializable
    private data class RawScreen(val t: Long, val type: String)

    @Serializable
    private data class RawNight(
        val name: String,
        val zone: String,
        val wakeDate: String,
        val nowMs: Long,
        val gtStartMs: Long,
        val gtEndMs: Long,
        val gtDurationMin: Long,
        val samples: List<RawSample>,
        val screen: List<RawScreen>
    )

    private data class BenchmarkCase(
        val name: String,
        val isReal: Boolean,
        val zone: ZoneId,
        val wakeDate: LocalDate,
        val nowMs: Long,
        val gtStartMs: Long,
        val gtEndMs: Long,
        val gtDurationMin: Long,
        val samples: List<SleepFusionEngine.ClassifySample>,
        val screen: List<SleepFusionEngine.ScreenEvent>
    )

    private data class EvalResult(
        val caseName: String,
        val detected: Boolean,
        val sotErrMin: Long,
        val wakeErrMin: Long,
        val tstErrMin: Long,
        val catastrophic: Boolean
    )

    private val defaultSchedule = SleepFusionEngine.SleepScheduleWindow(
        bedtimeHour = 23,
        bedtimeMinute = 0,
        wakeHour = 7,
        wakeMinute = 0,
        goalMinutes = 480
    )

    private fun ms(date: LocalDate, hour: Int, minute: Int, second: Int = 0, zone: ZoneId = ZoneId.of("UTC")): Long =
        date.atTime(hour, minute, second).atZone(zone).toInstant().toEpochMilli()

    private fun loadAllCases(): List<BenchmarkCase> {
        val cases = mutableListOf<BenchmarkCase>()

        // 1. Load 4 real hardware device nights (OnePlus 8T + Xiaomi aliothin)
        val stream = javaClass.classLoader!!.getResourceAsStream("sleep_benchmark/real_nights.json")!!
        val jsonText = stream.bufferedReader().readText()
        val rawNights = Json { ignoreUnknownKeys = true }.decodeFromString<List<RawNight>>(jsonText)
        for (n in rawNights) {
            cases.add(
                BenchmarkCase(
                    name = n.name,
                    isReal = true,
                    zone = ZoneId.of(n.zone),
                    wakeDate = LocalDate.parse(n.wakeDate),
                    nowMs = n.nowMs,
                    gtStartMs = n.gtStartMs,
                    gtEndMs = n.gtEndMs,
                    gtDurationMin = n.gtDurationMin,
                    samples = n.samples.map { SleepFusionEngine.ClassifySample(it.t, it.c, it.m, it.l) },
                    screen = n.screen.mapNotNull { ev ->
                        val typ = when (ev.type) {
                            "SCREEN_ON" -> SleepFusionEngine.ScreenEventType.SCREEN_ON
                            "SCREEN_OFF" -> SleepFusionEngine.ScreenEventType.SCREEN_OFF
                            "USER_UNLOCK" -> SleepFusionEngine.ScreenEventType.USER_UNLOCK
                            "ACTIVITY_ACTIVE" -> SleepFusionEngine.ScreenEventType.ACTIVITY_ACTIVE
                            else -> null
                        } ?: return@mapNotNull null
                        SleepFusionEngine.ScreenEvent(ev.t, typ)
                    }
                )
            )
        }

        // 2. Add 10 diverse synthetic adversarial nights
        val z = ZoneId.of("UTC")
        val d0 = LocalDate.of(2026, 12, 10)
        val d1 = LocalDate.of(2026, 12, 11)

        fun genSamples(
            startMs: Long,
            endMs: Long,
            stepMin: Long = 6L,
            fn: (Long) -> Triple<Int, Int, Int>?
        ): List<SleepFusionEngine.ClassifySample> {
            val out = mutableListOf<SleepFusionEngine.ClassifySample>()
            var t = startMs
            while (t <= endMs) {
                fn(t)?.let { (c, m, l) -> out.add(SleepFusionEngine.ClassifySample(t, c, m, l)) }
                t += stepMin * 60_000L
            }
            return out
        }

        // 5. Normal early bird (22:30 -> 06:30)
        cases.add(
            BenchmarkCase(
                name = "syn_normal_early_bird",
                isReal = false, zone = z, wakeDate = d1, nowMs = ms(d1, 10, 0),
                gtStartMs = ms(d0, 22, 30), gtEndMs = ms(d1, 6, 30), gtDurationMin = 480,
                samples = genSamples(ms(d0, 19, 0), ms(d1, 9, 30)) { t ->
                    if (t in ms(d0, 22, 35)..ms(d1, 6, 26)) Triple(92, 1, 1) else Triple(10, 6, 5)
                },
                screen = listOf(
                    SleepFusionEngine.ScreenEvent(ms(d0, 22, 20), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d0, 22, 30), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
                    SleepFusionEngine.ScreenEvent(ms(d1, 6, 30), SleepFusionEngine.ScreenEventType.SCREEN_ON),
                    SleepFusionEngine.ScreenEvent(ms(d1, 6, 30, 5), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d1, 6, 45), SleepFusionEngine.ScreenEventType.SCREEN_OFF)
                )
            )
        )

        // 6. Normal night owl (03:00 -> 11:00)
        cases.add(
            BenchmarkCase(
                name = "syn_normal_night_owl",
                isReal = false, zone = z, wakeDate = d1, nowMs = ms(d1, 13, 0),
                gtStartMs = ms(d1, 3, 0), gtEndMs = ms(d1, 11, 0), gtDurationMin = 480,
                samples = genSamples(ms(d0, 21, 0), ms(d1, 12, 30)) { t ->
                    if (t in ms(d1, 3, 6)..ms(d1, 10, 55)) Triple(94, 1, 1) else Triple(12, 6, 4)
                },
                screen = listOf(
                    SleepFusionEngine.ScreenEvent(ms(d1, 2, 10), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d1, 3, 0), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
                    SleepFusionEngine.ScreenEvent(ms(d1, 11, 0), SleepFusionEngine.ScreenEventType.SCREEN_ON),
                    SleepFusionEngine.ScreenEvent(ms(d1, 11, 0, 3), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d1, 11, 20), SleepFusionEngine.ScreenEventType.SCREEN_OFF)
                )
            )
        )

        // 7. 45-min Doze batch gap (00:30 -> 08:00, missing samples 03:15 -> 04:00)
        cases.add(
            BenchmarkCase(
                name = "syn_45m_doze_gap",
                isReal = false, zone = z, wakeDate = d1, nowMs = ms(d1, 8, 5),
                gtStartMs = ms(d1, 0, 30), gtEndMs = ms(d1, 8, 0), gtDurationMin = 450,
                samples = genSamples(ms(d0, 21, 0), ms(d1, 8, 5)) { t ->
                    when {
                        t in ms(d1, 3, 15)..ms(d1, 4, 0) -> null // 45m Doze silence
                        t in ms(d1, 0, 36)..ms(d1, 7, 56) -> Triple(95, 1, 1)
                        else -> Triple(12, 6, 4)
                    }
                },
                screen = listOf(
                    SleepFusionEngine.ScreenEvent(ms(d1, 0, 15), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d1, 0, 30), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
                    SleepFusionEngine.ScreenEvent(ms(d1, 8, 0), SleepFusionEngine.ScreenEventType.SCREEN_ON),
                    SleepFusionEngine.ScreenEvent(ms(d1, 8, 0, 4), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d1, 8, 4), SleepFusionEngine.ScreenEventType.ACTIVITY_ACTIVE)
                )
            )
        )

        // 8. Passive 10s notification flashes at bedtime & midnight
        cases.add(
            BenchmarkCase(
                name = "syn_passive_notif_flashes",
                isReal = false, zone = z, wakeDate = d1, nowMs = ms(d1, 10, 0),
                gtStartMs = ms(d0, 23, 30), gtEndMs = ms(d1, 7, 15), gtDurationMin = 465,
                samples = genSamples(ms(d0, 21, 0), ms(d1, 9, 0)) { t ->
                    if (t in ms(d0, 23, 35)..ms(d1, 7, 12)) Triple(91, 1, 1) else Triple(15, 6, 4)
                },
                screen = listOf(
                    SleepFusionEngine.ScreenEvent(ms(d0, 23, 20), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d0, 23, 30), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
                    SleepFusionEngine.ScreenEvent(ms(d1, 0, 15), SleepFusionEngine.ScreenEventType.SCREEN_ON),
                    SleepFusionEngine.ScreenEvent(ms(d1, 0, 15, 10), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
                    SleepFusionEngine.ScreenEvent(ms(d1, 2, 30), SleepFusionEngine.ScreenEventType.SCREEN_ON),
                    SleepFusionEngine.ScreenEvent(ms(d1, 2, 30, 10), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
                    SleepFusionEngine.ScreenEvent(ms(d1, 5, 0), SleepFusionEngine.ScreenEventType.SCREEN_ON),
                    SleepFusionEngine.ScreenEvent(ms(d1, 5, 0, 10), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 15), SleepFusionEngine.ScreenEventType.SCREEN_ON),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 15, 4), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 30), SleepFusionEngine.ScreenEventType.SCREEN_OFF)
                )
            )
        )

        // 9. Brief 3-min bathroom wake at 03:20 (23:45 -> 07:30)
        cases.add(
            BenchmarkCase(
                name = "syn_brief_bathroom_wake",
                isReal = false, zone = z, wakeDate = d1, nowMs = ms(d1, 10, 0),
                gtStartMs = ms(d0, 23, 45), gtEndMs = ms(d1, 7, 30), gtDurationMin = 462,
                samples = genSamples(ms(d0, 21, 0), ms(d1, 9, 0)) { t ->
                    when {
                        t in ms(d1, 3, 19)..ms(d1, 3, 25) -> Triple(30, 6, 2)
                        t in ms(d0, 23, 50)..ms(d1, 7, 26) -> Triple(92, 1, 1)
                        else -> Triple(12, 6, 5)
                    }
                },
                screen = listOf(
                    SleepFusionEngine.ScreenEvent(ms(d0, 23, 35), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d0, 23, 45), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
                    SleepFusionEngine.ScreenEvent(ms(d1, 3, 20), SleepFusionEngine.ScreenEventType.SCREEN_ON),
                    SleepFusionEngine.ScreenEvent(ms(d1, 3, 20, 3), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d1, 3, 23), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 30), SleepFusionEngine.ScreenEventType.SCREEN_ON),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 30, 3), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 50), SleepFusionEngine.ScreenEventType.SCREEN_OFF)
                )
            )
        )

        // 10. Morning charger stillness (00:00 -> 07:45 wake + 15m awake + 55m motionless on charger in dim room)
        cases.add(
            BenchmarkCase(
                name = "syn_morning_charger_stillness",
                isReal = false, zone = z, wakeDate = d1, nowMs = ms(d1, 12, 0),
                gtStartMs = ms(d1, 0, 0), gtEndMs = ms(d1, 7, 45), gtDurationMin = 465,
                samples = genSamples(ms(d0, 21, 0), ms(d1, 10, 30)) { t ->
                    when {
                        t in ms(d1, 0, 6)..ms(d1, 7, 42) -> Triple(92, 1, 1)
                        t in ms(d1, 7, 46)..ms(d1, 8, 2) -> Triple(24, 6, 2)
                        t in ms(d1, 8, 6)..ms(d1, 8, 55) -> Triple(93, 1, 2) // motionless on charger!
                        else -> Triple(8, 6, 6)
                    }
                },
                screen = listOf(
                    SleepFusionEngine.ScreenEvent(ms(d0, 23, 50), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d1, 0, 0), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 45), SleepFusionEngine.ScreenEventType.SCREEN_ON),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 45, 3), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 48), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 55), SleepFusionEngine.ScreenEventType.SCREEN_ON),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 55, 2), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 58), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
                    SleepFusionEngine.ScreenEvent(ms(d1, 9, 0), SleepFusionEngine.ScreenEventType.SCREEN_ON),
                    SleepFusionEngine.ScreenEvent(ms(d1, 9, 0, 2), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d1, 9, 25), SleepFusionEngine.ScreenEventType.SCREEN_OFF)
                )
            )
        )

        // 11. 15-min restless dark tossing without unlock (00:15 -> 08:30)
        cases.add(
            BenchmarkCase(
                name = "syn_restless_dark_tossing",
                isReal = false, zone = z, wakeDate = d1, nowMs = ms(d1, 11, 0),
                gtStartMs = ms(d1, 0, 15), gtEndMs = ms(d1, 8, 30), gtDurationMin = 495,
                samples = genSamples(ms(d0, 21, 0), ms(d1, 10, 0)) { t ->
                    when {
                        t in ms(d1, 6, 10)..ms(d1, 6, 25) -> Triple(42, 6, 1) // restless toss, dark, no unlock
                        t in ms(d1, 0, 20)..ms(d1, 8, 26) -> Triple(90, 2, 1)
                        else -> Triple(10, 6, 5)
                    }
                },
                screen = listOf(
                    SleepFusionEngine.ScreenEvent(ms(d1, 0, 5), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d1, 0, 15), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
                    SleepFusionEngine.ScreenEvent(ms(d1, 8, 30), SleepFusionEngine.ScreenEventType.SCREEN_ON),
                    SleepFusionEngine.ScreenEvent(ms(d1, 8, 30, 3), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d1, 8, 50), SleepFusionEngine.ScreenEventType.SCREEN_OFF)
                )
            )
        )

        // 12. Split morning sleep (00:00 -> 06:00, 35m awake, 06:35 -> 08:45; total sleep = 490m)
        cases.add(
            BenchmarkCase(
                name = "syn_split_morning_sleep",
                isReal = false, zone = z, wakeDate = d1, nowMs = ms(d1, 11, 0),
                gtStartMs = ms(d1, 0, 0), gtEndMs = ms(d1, 8, 45), gtDurationMin = 490,
                samples = genSamples(ms(d0, 21, 0), ms(d1, 10, 30)) { t ->
                    when {
                        t in ms(d1, 0, 5)..ms(d1, 5, 58) -> Triple(92, 1, 1)
                        t in ms(d1, 6, 2)..ms(d1, 6, 32) -> Triple(18, 6, 2)
                        t in ms(d1, 6, 38)..ms(d1, 8, 42) -> Triple(91, 1, 1)
                        else -> Triple(10, 6, 5)
                    }
                },
                screen = listOf(
                    SleepFusionEngine.ScreenEvent(ms(d0, 23, 50), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d1, 0, 0), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
                    SleepFusionEngine.ScreenEvent(ms(d1, 6, 0), SleepFusionEngine.ScreenEventType.SCREEN_ON),
                    SleepFusionEngine.ScreenEvent(ms(d1, 6, 0, 3), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d1, 6, 35), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
                    SleepFusionEngine.ScreenEvent(ms(d1, 8, 45), SleepFusionEngine.ScreenEventType.SCREEN_ON),
                    SleepFusionEngine.ScreenEvent(ms(d1, 8, 45, 3), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d1, 9, 10), SleepFusionEngine.ScreenEventType.SCREEN_OFF)
                )
            )
        )

        // 13. Night owl phone idle on desk 21:30-23:45, active 23:45-01:15, real sleep 01:15 -> 08:45
        cases.add(
            BenchmarkCase(
                name = "syn_night_owl_desk_idle_before_bed",
                isReal = false, zone = z, wakeDate = d1, nowMs = ms(d1, 12, 0),
                gtStartMs = ms(d1, 1, 15), gtEndMs = ms(d1, 8, 45), gtDurationMin = 450,
                samples = genSamples(ms(d0, 21, 0), ms(d1, 10, 30)) { t ->
                    when {
                        t in ms(d0, 21, 35)..ms(d0, 23, 40) -> Triple(76, 1, 3) // desk idle in lit room
                        t in ms(d0, 23, 45)..ms(d1, 1, 14) -> Triple(10, 6, 3)
                        t in ms(d1, 1, 20)..ms(d1, 8, 42) -> Triple(94, 1, 1)
                        else -> Triple(8, 6, 6)
                    }
                },
                screen = listOf(
                    SleepFusionEngine.ScreenEvent(ms(d0, 21, 20), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d0, 21, 30), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
                    SleepFusionEngine.ScreenEvent(ms(d0, 23, 45), SleepFusionEngine.ScreenEventType.SCREEN_ON),
                    SleepFusionEngine.ScreenEvent(ms(d0, 23, 45, 2), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d1, 1, 15), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
                    SleepFusionEngine.ScreenEvent(ms(d1, 8, 45), SleepFusionEngine.ScreenEventType.SCREEN_ON),
                    SleepFusionEngine.ScreenEvent(ms(d1, 8, 45, 3), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d1, 9, 15), SleepFusionEngine.ScreenEventType.SCREEN_OFF)
                )
            )
        )

        // 14. Sensor-only (no UsageStats permission), clean 23:15 -> 07:05
        cases.add(
            BenchmarkCase(
                name = "syn_no_usage_permission_clean",
                isReal = false, zone = z, wakeDate = d1, nowMs = ms(d1, 10, 0),
                gtStartMs = ms(d0, 23, 15), gtEndMs = ms(d1, 7, 5), gtDurationMin = 470,
                samples = genSamples(ms(d0, 20, 0), ms(d1, 9, 0)) { t ->
                    if (t in ms(d0, 23, 18)..ms(d1, 7, 2)) Triple(91, 1, 1) else Triple(12, 6, 5)
                },
                screen = emptyList()
            )
        )

        // 15. Watching 2-hour movie in bed with screen ON (22:00-00:00 stationary on stand, lgt=1, mot=1), real sleep 00:00 -> 07:30
        cases.add(
            BenchmarkCase(
                name = "syn_movie_in_bed_screen_on",
                isReal = false, zone = z, wakeDate = d1, nowMs = ms(d1, 10, 0),
                gtStartMs = ms(d1, 0, 0), gtEndMs = ms(d1, 7, 30), gtDurationMin = 450,
                samples = genSamples(ms(d0, 21, 0), ms(d1, 9, 0)) { t ->
                    when {
                        t in ms(d0, 22, 0)..ms(d0, 23, 58) -> Triple(82, 1, 1) // phone motionless on stand playing movie!
                        t in ms(d1, 0, 5)..ms(d1, 7, 26) -> Triple(94, 1, 1)
                        else -> Triple(12, 6, 5)
                    }
                },
                screen = listOf(
                    SleepFusionEngine.ScreenEvent(ms(d0, 21, 58), SleepFusionEngine.ScreenEventType.SCREEN_ON),
                    SleepFusionEngine.ScreenEvent(ms(d0, 21, 58, 2), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d0, 22, 0), SleepFusionEngine.ScreenEventType.ACTIVITY_ACTIVE),
                    SleepFusionEngine.ScreenEvent(ms(d1, 0, 0), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 30), SleepFusionEngine.ScreenEventType.SCREEN_ON),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 30, 3), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 50), SleepFusionEngine.ScreenEventType.SCREEN_OFF)
                )
            )
        )

        // 16. Alarm snooze storm (4 brief 20s lockscreen snoozes 07:00, 07:05, 07:10, 07:15; real wake 07:25)
        cases.add(
            BenchmarkCase(
                name = "syn_alarm_snooze_storm",
                isReal = false, zone = z, wakeDate = d1, nowMs = ms(d1, 10, 0),
                gtStartMs = ms(d0, 23, 30), gtEndMs = ms(d1, 7, 25), gtDurationMin = 475,
                samples = genSamples(ms(d0, 21, 0), ms(d1, 9, 0)) { t ->
                    when {
                        t in ms(d0, 23, 35)..ms(d1, 6, 58) -> Triple(93, 1, 1)
                        t in ms(d1, 7, 0)..ms(d1, 7, 22) -> Triple(74, 3, 1) // light snoozing between alarms
                        else -> Triple(10, 6, 5)
                    }
                },
                screen = listOf(
                    SleepFusionEngine.ScreenEvent(ms(d0, 23, 20), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d0, 23, 30), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
                    // 4 alarm snoozes (screen on 20s, no unlock)
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 0), SleepFusionEngine.ScreenEventType.SCREEN_ON),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 0, 20), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 5), SleepFusionEngine.ScreenEventType.SCREEN_ON),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 5, 20), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 10), SleepFusionEngine.ScreenEventType.SCREEN_ON),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 10, 20), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 15), SleepFusionEngine.ScreenEventType.SCREEN_ON),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 15, 20), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
                    // Real wake at 07:25
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 25), SleepFusionEngine.ScreenEventType.SCREEN_ON),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 25, 3), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 45), SleepFusionEngine.ScreenEventType.SCREEN_OFF)
                )
            )
        )

        // 17. Insomnia / 45m sleep-onset latency (phone off at 23:00, restless tossing 23:00-23:45, asleep 23:45 -> 07:15)
        cases.add(
            BenchmarkCase(
                name = "syn_insomnia_45m_onset_latency",
                isReal = false, zone = z, wakeDate = d1, nowMs = ms(d1, 10, 0),
                gtStartMs = ms(d0, 23, 45), gtEndMs = ms(d1, 7, 15), gtDurationMin = 450,
                samples = genSamples(ms(d0, 21, 0), ms(d1, 9, 0)) { t ->
                    when {
                        t in ms(d0, 23, 0)..ms(d0, 23, 42) -> Triple(34, 5, 1) // tossing awake in bed
                        t in ms(d0, 23, 47)..ms(d1, 7, 12) -> Triple(92, 1, 1)
                        else -> Triple(10, 6, 5)
                    }
                },
                screen = listOf(
                    SleepFusionEngine.ScreenEvent(ms(d0, 22, 50), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d0, 23, 0), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 15), SleepFusionEngine.ScreenEventType.SCREEN_ON),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 15, 3), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 40), SleepFusionEngine.ScreenEventType.SCREEN_OFF)
                )
            )
        )

        // 18. Weekend +3h sleep-in (02:00 -> 11:30, 9.5h sleep well past 07:00 weekday goal)
        cases.add(
            BenchmarkCase(
                name = "syn_weekend_sleep_in",
                isReal = false, zone = z, wakeDate = d1, nowMs = ms(d1, 13, 0),
                gtStartMs = ms(d1, 2, 0), gtEndMs = ms(d1, 11, 30), gtDurationMin = 570,
                samples = genSamples(ms(d0, 21, 0), ms(d1, 12, 30)) { t ->
                    when {
                        t in ms(d1, 2, 5)..ms(d1, 8, 0) -> Triple(94, 1, 1)
                        t in ms(d1, 8, 6)..ms(d1, 11, 25) -> Triple(89, 1, 2) // morning dim room
                        else -> Triple(10, 6, 5)
                    }
                },
                screen = listOf(
                    SleepFusionEngine.ScreenEvent(ms(d1, 1, 30), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d1, 2, 0), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
                    SleepFusionEngine.ScreenEvent(ms(d1, 11, 30), SleepFusionEngine.ScreenEventType.SCREEN_ON),
                    SleepFusionEngine.ScreenEvent(ms(d1, 11, 30, 3), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d1, 11, 55), SleepFusionEngine.ScreenEventType.SCREEN_OFF)
                )
            )
        )

        // 19. 60-minute deep Doze batch gap (00:00 -> 07:45, missing samples 02:30 -> 03:30)
        cases.add(
            BenchmarkCase(
                name = "syn_60m_doze_gap",
                isReal = false, zone = z, wakeDate = d1, nowMs = ms(d1, 10, 0),
                gtStartMs = ms(d1, 0, 0), gtEndMs = ms(d1, 7, 45), gtDurationMin = 465,
                samples = genSamples(ms(d0, 21, 0), ms(d1, 9, 0)) { t ->
                    when {
                        t in ms(d1, 2, 30)..ms(d1, 3, 30) -> null // 60m Doze silence
                        t in ms(d1, 0, 5)..ms(d1, 7, 42) -> Triple(94, 1, 1)
                        else -> Triple(12, 6, 5)
                    }
                },
                screen = listOf(
                    SleepFusionEngine.ScreenEvent(ms(d0, 23, 45), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d1, 0, 0), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 45), SleepFusionEngine.ScreenEventType.SCREEN_ON),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 45, 3), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d1, 8, 5), SleepFusionEngine.ScreenEventType.SCREEN_OFF)
                )
            )
        )

        // 20. Short 4-hour crunch night (02:30 -> 06:30)
        cases.add(
            BenchmarkCase(
                name = "syn_short_4h_night",
                isReal = false, zone = z, wakeDate = d1, nowMs = ms(d1, 9, 0),
                gtStartMs = ms(d1, 2, 30), gtEndMs = ms(d1, 6, 30), gtDurationMin = 240,
                samples = genSamples(ms(d0, 21, 0), ms(d1, 8, 30)) { t ->
                    if (t in ms(d1, 2, 35)..ms(d1, 6, 26)) Triple(93, 1, 1) else Triple(10, 6, 5)
                },
                screen = listOf(
                    SleepFusionEngine.ScreenEvent(ms(d1, 2, 10), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d1, 2, 30), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
                    SleepFusionEngine.ScreenEvent(ms(d1, 6, 30), SleepFusionEngine.ScreenEventType.SCREEN_ON),
                    SleepFusionEngine.ScreenEvent(ms(d1, 6, 30, 3), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d1, 6, 55), SleepFusionEngine.ScreenEventType.SCREEN_OFF)
                )
            )
        )

        // 21. Midnight 25-min doomscroll (23:30 -> 02:30 sleep, 02:30 -> 02:55 active phone use, 02:55 -> 07:30 sleep; TST = 455m)
        cases.add(
            BenchmarkCase(
                name = "syn_midnight_25m_doomscroll",
                isReal = false, zone = z, wakeDate = d1, nowMs = ms(d1, 10, 0),
                gtStartMs = ms(d0, 23, 30), gtEndMs = ms(d1, 7, 30), gtDurationMin = 455,
                samples = genSamples(ms(d0, 21, 0), ms(d1, 9, 0)) { t ->
                    when {
                        t in ms(d0, 23, 35)..ms(d1, 2, 28) -> Triple(92, 1, 1)
                        t in ms(d1, 2, 32)..ms(d1, 2, 53) -> Triple(15, 6, 2)
                        t in ms(d1, 3, 0)..ms(d1, 7, 26) -> Triple(92, 1, 1)
                        else -> Triple(10, 6, 5)
                    }
                },
                screen = listOf(
                    SleepFusionEngine.ScreenEvent(ms(d0, 23, 20), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d0, 23, 30), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
                    SleepFusionEngine.ScreenEvent(ms(d1, 2, 30), SleepFusionEngine.ScreenEventType.SCREEN_ON),
                    SleepFusionEngine.ScreenEvent(ms(d1, 2, 30, 3), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d1, 2, 55), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 30), SleepFusionEngine.ScreenEventType.SCREEN_ON),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 30, 3), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 50), SleepFusionEngine.ScreenEventType.SCREEN_OFF)
                )
            )
        )

        // 22. Dim-room physical book reading before bed (22:30-23:15 lamp on lgt=3, phone off, then lights out 23:15 -> 07:00)
        cases.add(
            BenchmarkCase(
                name = "syn_dim_room_reading_before_bed",
                isReal = false, zone = z, wakeDate = d1, nowMs = ms(d1, 10, 0),
                gtStartMs = ms(d0, 23, 15), gtEndMs = ms(d1, 7, 0), gtDurationMin = 465,
                samples = genSamples(ms(d0, 21, 0), ms(d1, 9, 0)) { t ->
                    when {
                        t in ms(d0, 22, 30)..ms(d0, 23, 12) -> Triple(52, 4, 3) // bedside lamp on, occasional shift
                        t in ms(d0, 23, 18)..ms(d1, 6, 56) -> Triple(93, 1, 1)
                        else -> Triple(10, 6, 5)
                    }
                },
                screen = listOf(
                    SleepFusionEngine.ScreenEvent(ms(d0, 22, 20), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d0, 22, 30), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 0), SleepFusionEngine.ScreenEventType.SCREEN_ON),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 0, 3), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
                    SleepFusionEngine.ScreenEvent(ms(d1, 7, 25), SleepFusionEngine.ScreenEventType.SCREEN_OFF)
                )
            )
        )

        return cases
    }

    private fun evalCandidate(case: BenchmarkCase, cand: SleepFusionEngine.DetectedSleepCandidate?): EvalResult {
        if (cand == null) {
            return EvalResult(case.name, false, 999, 999, 999, true)
        }
        val sotErr = abs(cand.startTimeEpochMs - case.gtStartMs) / 60_000L
        val wakeErr = abs(cand.endTimeEpochMs - case.gtEndMs) / 60_000L
        val tstErr = abs(cand.durationMinutes - case.gtDurationMin)
        val catastrophic = sotErr > 30L || wakeErr > 30L || tstErr > 30L
        return EvalResult(case.name, true, sotErr, wakeErr, tstErr, catastrophic)
    }

    private fun runBaseline(case: BenchmarkCase): SleepFusionEngine.DetectedSleepCandidate? {
        return SleepFusionEngine.reconstructFromClassifySamples(
            targetWakeDate = case.wakeDate,
            classifySamples = case.samples,
            screenEvents = case.screen,
            schedule = defaultSchedule,
            nowMs = case.nowMs,
            zone = case.zone
        ) ?: SleepFusionEngine.detectFromScreenEvents(
            targetWakeDate = case.wakeDate,
            screenEvents = case.screen,
            classifySamples = case.samples,
            schedule = defaultSchedule,
            nowMs = case.nowMs,
            zone = case.zone
        )
    }

    private fun printReport(label: String, results: List<EvalResult>) {
        println("\n================ $label ================")
        println(String.format("%-42s | %-4s | %6s | %6s | %6s | %s", "CASE", "DET", "SOT_E", "WAKE_E", "TST_E", "STATUS"))
        println("-".repeat(86))
        for (r in results) {
            val status = when {
                !r.detected -> "MISS"
                r.catastrophic -> "CATASTROPHIC"
                else -> "OK"
            }
            println(
                String.format(
                    "%-42s | %-4s | %5dm | %5dm | %5dm | %s",
                    r.caseName, if (r.detected) "YES" else "NO", r.sotErrMin, r.wakeErrMin, r.tstErrMin, status
                )
            )
        }
        val detected = results.filter { it.detected }
        val sotMae = if (detected.isNotEmpty()) detected.map { it.sotErrMin }.average() else 999.0
        val wakeMae = if (detected.isNotEmpty()) detected.map { it.wakeErrMin }.average() else 999.0
        val tstMae = if (detected.isNotEmpty()) detected.map { it.tstErrMin }.average() else 999.0
        val catCount = results.count { it.catastrophic }
        val composite = sotMae + wakeMae + tstMae + catCount * 60.0
        println("-".repeat(86))
        println(
            String.format(
                "SUMMARY [%s]: Detected=%d/%d | SOT_MAE=%.1fm | WAKE_MAE=%.1fm | TST_MAE=%.1fm | Catastrophic=%d/%d | Composite=%.1f",
                label, detected.size, results.size, sotMae, wakeMae, tstMae, catCount, results.size, composite
            )
        )
    }

    @Test
    fun benchmarkBaselineVsHmm() {
        val cases = loadAllCases()
        val baselineResults = cases.map { evalCandidate(it, runBaseline(it)) }
        val hmmResults = cases.map {
            evalCandidate(
                it,
                SleepHmmEngine.detectSleep(
                    targetWakeDate = it.wakeDate,
                    classifySamples = it.samples,
                    screenEvents = it.screen,
                    schedule = defaultSchedule,
                    nowMs = it.nowMs,
                    zone = it.zone
                )
            )
        }

        printReport("ITER 0 - BASELINE (SleepFusionEngine if/else)", baselineResults)
        printReport("ITER 6/7 - HMM VITERBI v6 (Optimal Split + Adaptive Prior)", hmmResults)

        println("\n================ REAL NIGHTS DETAILED READOUT ================")
        val tf = java.time.format.DateTimeFormatter.ofPattern("MMM dd HH:mm:ss")
        for (c in cases.filter { it.isReal }) {
            val base = runBaseline(c)
            val hmm = SleepHmmEngine.detectSleep(
                targetWakeDate = c.wakeDate,
                classifySamples = c.samples,
                screenEvents = c.screen,
                schedule = defaultSchedule,
                nowMs = c.nowMs,
                zone = c.zone
            )
            fun fmtRange(s: Long, e: Long, dur: Long): String {
                val st = java.time.Instant.ofEpochMilli(s).atZone(c.zone).format(tf)
                val en = java.time.Instant.ofEpochMilli(e).atZone(c.zone).format(tf)
                return "$st -> $en (${dur / 60}h ${dur % 60}m)"
            }
            println("[${c.name}] (${c.zone})")
            println("  Reality:  ${fmtRange(c.gtStartMs, c.gtEndMs, c.gtDurationMin)}")
            println("  Baseline: ${base?.let { fmtRange(it.startTimeEpochMs, it.endTimeEpochMs, it.durationMinutes) } ?: "NONE"}")
            println("  HMM v6:   ${hmm?.let { fmtRange(it.startTimeEpochMs, it.endTimeEpochMs, it.durationMinutes) + " | awake=${it.awakeMinutes}m | wakes=${it.interruptionCount} | q=${it.qualityScore}" } ?: "NONE"}")
        }

        assertTrue("HMM should detect all ${cases.size} nights", hmmResults.count { it.detected } == cases.size)
        assertTrue("HMM catastrophic errors should be <= 1/${cases.size}", hmmResults.count { it.catastrophic } <= 1)
    }
}

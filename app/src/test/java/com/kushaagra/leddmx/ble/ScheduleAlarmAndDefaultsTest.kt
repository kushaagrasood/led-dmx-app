package com.kushaagra.leddmx.ble

import com.kushaagra.leddmx.data.ActiveLightSource
import com.kushaagra.leddmx.data.BeatPalette
import com.kushaagra.leddmx.data.DEFAULT_DEVICE_NAME
import com.kushaagra.leddmx.data.DEFAULT_MAC
import com.kushaagra.leddmx.data.DEFAULT_SWATCHES
import com.kushaagra.leddmx.data.DefaultQuickScenes
import com.kushaagra.leddmx.data.RgbColor
import com.kushaagra.leddmx.data.SceneTargetType
import com.kushaagra.leddmx.data.ScheduleItem
import com.kushaagra.leddmx.data.SleepDuration
import com.kushaagra.leddmx.data.StripMicEqMode
import com.kushaagra.leddmx.data.StripPreferences
import com.kushaagra.leddmx.data.SyncSource
import com.kushaagra.leddmx.data.SyncTab
import com.kushaagra.leddmx.data.TimerAction
import com.kushaagra.leddmx.data.WeekdayMask
import com.kushaagra.leddmx.service.ScheduleAlarmScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

class ScheduleAlarmAndDefaultsTest {

    private val zone = ZoneId.of("UTC")

    @Test
    fun defaults_leaveDeviceMacEmptyForPrivacy() {
        val prefs = StripPreferences()
        assertEquals("", DEFAULT_MAC)
        assertEquals("No strip paired", DEFAULT_DEVICE_NAME)
        assertEquals("", prefs.deviceMac)
        assertEquals("No strip paired", prefs.deviceName)
        assertEquals(StripMicEqMode.CLASSIC_BARS, prefs.stripMicEqMode)
        assertEquals(false, prefs.stripMicMusicChannel)
        assertEquals(BeatPalette.PASTEL_GOLD, prefs.beatPalette)
        assertEquals(false, prefs.scheduleAlertsEnabled)
        assertEquals(ActiveLightSource.SOLID_COLOR, prefs.activeLightSource)
        assertEquals(false, prefs.restoreFullBrightnessOnPowerOn)
        assertEquals(false, prefs.quickScenesSeeded)
    }

    @Test
    fun defaultSwatches_areEightVividLedPrimariesInOrder() {
        val expectedHexes = listOf(
            "#FF0000",
            "#FF6A00",
            "#FFFF00",
            "#00FF00",
            "#00FFFF",
            "#0000FF",
            "#9000FF",
            "#FF00AA",
        )
        assertEquals(8, DEFAULT_SWATCHES.size)
        assertEquals(expectedHexes, DEFAULT_SWATCHES.map { it.toHex() })
    }

    @Test
    fun defaultQuickScenes_matchLockedContractAndSafeBrightness() {
        assertEquals(4, DefaultQuickScenes.size)
        assertTrue(DefaultQuickScenes.all { it.brightness in 1..100 })
        assertTrue(DefaultQuickScenes.all { it.isBuiltIn })

        val focus = DefaultQuickScenes[0]
        assertEquals("Focus", focus.label)
        assertEquals(SceneTargetType.KELVIN, focus.targetType)
        assertEquals(5200, focus.kelvin)
        assertEquals(90, focus.brightness)
        assertEquals(LedDmxProtocol.kelvinToRgb(5200), focus.color)
        assertNull(focus.modeCode)

        val gaming = DefaultQuickScenes[1]
        assertEquals("Gaming", gaming.label)
        assertEquals(SceneTargetType.DMX_MODE, gaming.targetType)
        assertEquals(39, gaming.modeCode)
        assertEquals(75, gaming.modeSpeed)
        assertEquals(95, gaming.brightness)

        val sunset = DefaultQuickScenes[2]
        assertEquals("Sunset", sunset.label)
        assertEquals(SceneTargetType.SOLID_RGB, sunset.targetType)
        assertEquals(RgbColor(0xFF, 0x7E, 0x5F), sunset.color)
        assertEquals(80, sunset.brightness)
        assertNull(sunset.kelvin)

        val night = DefaultQuickScenes[3]
        assertEquals("Night", night.label)
        assertEquals(SceneTargetType.KELVIN, night.targetType)
        assertEquals(2700, night.kelvin)
        assertEquals(15, night.brightness)
        assertEquals(LedDmxProtocol.kelvinToRgb(2700), night.color)
    }

    @Test
    fun enumLookups_fallBackSafely() {
        assertEquals(SleepDuration.MIN_15, SleepDuration.fromMinutes(15))
        assertEquals(SleepDuration.MIN_30, SleepDuration.fromMinutes(30))
        assertEquals(SleepDuration.MIN_60, SleepDuration.fromMinutes(60))
        assertNull(SleepDuration.fromMinutes(45))

        assertEquals(StripMicEqMode.BASS_FLASH, StripMicEqMode.fromCode(4))
        assertEquals(StripMicEqMode.CLASSIC_BARS, StripMicEqMode.fromCode(99))

        assertEquals(BeatPalette.NEON_CYBER, BeatPalette.fromId("neon_cyber"))
        assertEquals(BeatPalette.PASTEL_GOLD, BeatPalette.fromId("unknown"))

        assertEquals(ActiveLightSource.STRIP_MIC, ActiveLightSource.fromId("strip_mic"))
        assertEquals(ActiveLightSource.SOLID_COLOR, ActiveLightSource.fromId("now_playing"))
        assertEquals(ActiveLightSource.SOLID_COLOR, ActiveLightSource.fromId(null))
        assertEquals(ActiveLightSource.SOLID_COLOR, ActiveLightSource.fromId("unknown"))

        assertEquals(listOf(SyncTab.STRIP_MIC, SyncTab.PHONE_BEAT), SyncTab.entries)
        assertEquals(listOf(SyncSource.NONE, SyncSource.STRIP_MIC, SyncSource.PHONE_MIC), SyncSource.entries)

        assertEquals(SceneTargetType.DMX_MODE, SceneTargetType.fromId("dmx_mode"))
        assertEquals(SceneTargetType.SOLID_RGB, SceneTargetType.fromId("unknown"))
    }

    @Test
    fun computeNextTrigger_disabledReturnsNull() {
        val now = ZonedDateTime.of(2026, 12, 28, 10, 0, 0, 0, zone)
        val item = ScheduleItem(1L, 12, 0, TimerAction.TURN_ON, WeekdayMask.EVERY_DAY, isEnabled = false)
        assertNull(ScheduleAlarmScheduler.computeNextTriggerEpochMs(item, now))
    }

    @Test
    fun computeNextTrigger_oneShotSameDayAndRollover() {
        val now = ZonedDateTime.of(2026, 12, 28, 10, 30, 0, 0, zone) // Monday

        val laterToday = ScheduleItem(1L, 11, 0, TimerAction.TURN_ON, 0, isEnabled = true)
        val expectedToday = ZonedDateTime.of(2026, 12, 28, 11, 0, 0, 0, zone).toInstant().toEpochMilli()
        assertEquals(expectedToday, ScheduleAlarmScheduler.computeNextTriggerEpochMs(laterToday, now))

        val earlierToday = ScheduleItem(2L, 10, 30, TimerAction.TURN_OFF, 0, isEnabled = true)
        val expectedTomorrow = ZonedDateTime.of(2026, 12, 29, 10, 30, 0, 0, zone).toInstant().toEpochMilli()
        assertEquals(expectedTomorrow, ScheduleAlarmScheduler.computeNextTriggerEpochMs(earlierToday, now))
    }

    @Test
    fun computeNextTrigger_repeatingSkipsPastTimeAndMatchesNextWeekday() {
        val now = ZonedDateTime.of(2026, 12, 28, 18, 0, 0, 0, zone) // Monday

        // Monday + Wednesday at 08:00 -> Monday 08:00 passed, so Wednesday Dec 30 08:00.
        val monWed = ScheduleItem(
            id = 3L,
            hour = 8,
            minute = 0,
            actionCode = TimerAction.AUTO,
            daysBitmask = WeekdayMask.MON or WeekdayMask.WED,
            isEnabled = true,
        )
        val expectedWed = ZonedDateTime.of(2026, 12, 30, 8, 0, 0, 0, zone).toInstant().toEpochMilli()
        assertEquals(expectedWed, ScheduleAlarmScheduler.computeNextTriggerEpochMs(monWed, now))

        // Only Monday at 17:00 -> rolls to next Monday Jan 4, 2027 17:00.
        val monOnly = ScheduleItem(
            id = 4L,
            hour = 17,
            minute = 0,
            actionCode = TimerAction.TURN_OFF,
            daysBitmask = WeekdayMask.MON,
            isEnabled = true,
        )
        val expectedNextMon = ZonedDateTime.of(2027, 1, 4, 17, 0, 0, 0, zone).toInstant().toEpochMilli()
        assertEquals(expectedNextMon, ScheduleAlarmScheduler.computeNextTriggerEpochMs(monOnly, now))
    }

    @Test
    fun isScheduleDueAt_checksEnabledIdTimeAndWeekdayMask() {
        val mondayEvening = LocalDateTime.of(2026, 12, 28, 18, 30, 45) // Monday

        val matchingWeekday = ScheduleItem(
            id = 1L,
            hour = 18,
            minute = 30,
            actionCode = TimerAction.TURN_ON,
            daysBitmask = WeekdayMask.MON or WeekdayMask.FRI,
            isEnabled = true,
        )
        assertTrue(ScheduleAlarmScheduler.isScheduleDueAt(matchingWeekday, mondayEvening))

        val nonMatchingWeekday = matchingWeekday.copy(daysBitmask = WeekdayMask.TUE)
        assertFalse(ScheduleAlarmScheduler.isScheduleDueAt(nonMatchingWeekday, mondayEvening))

        val oneShot = matchingWeekday.copy(daysBitmask = 0)
        assertTrue(ScheduleAlarmScheduler.isScheduleDueAt(oneShot, mondayEvening))

        val disabled = matchingWeekday.copy(isEnabled = false)
        assertFalse(ScheduleAlarmScheduler.isScheduleDueAt(disabled, mondayEvening))

        val unsaved = matchingWeekday.copy(id = 0L)
        assertFalse(ScheduleAlarmScheduler.isScheduleDueAt(unsaved, mondayEvening))

        val wrongMinute = matchingWeekday.copy(minute = 31)
        assertFalse(ScheduleAlarmScheduler.isScheduleDueAt(wrongMinute, mondayEvening))
    }

    @Test
    fun tryClaimInMemory_deduplicatesSameOccurrenceAndAllowsNextDay() {
        val claimed = mutableMapOf<Long, Long>()
        val day1Key = ScheduleAlarmScheduler.computeOccurrenceKey(
            date = LocalDate.of(2026, 12, 28),
            hour = 18,
            minute = 30,
        )
        val day2Key = ScheduleAlarmScheduler.computeOccurrenceKey(
            date = LocalDate.of(2026, 12, 29),
            hour = 18,
            minute = 30,
        )

        assertTrue(ScheduleAlarmScheduler.tryClaimInMemory(claimed, scheduleId = 7L, occurrenceKey = day1Key))
        assertFalse(ScheduleAlarmScheduler.tryClaimInMemory(claimed, scheduleId = 7L, occurrenceKey = day1Key))
        assertTrue(ScheduleAlarmScheduler.tryClaimInMemory(claimed, scheduleId = 7L, occurrenceKey = day2Key))
        assertFalse(ScheduleAlarmScheduler.tryClaimInMemory(claimed, scheduleId = 7L, occurrenceKey = day2Key))
        assertTrue(ScheduleAlarmScheduler.tryClaimInMemory(claimed, scheduleId = 8L, occurrenceKey = day2Key))
    }
}

package com.asdamp.x_day.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DateModelTest {

    private fun modelWithTarget(targetMs: Long, showAll: Boolean = true) = DateModel(
        id = 0,
        targetMs = targetMs,
        createdAtMs = 0L,
        description = "test",
        color = 0,
        notificationEnabled = false,
        imageUri = null,
        showYears = showAll,
        showMonths = showAll,
        showWeeks = showAll,
        showDays = showAll,
        showHours = showAll,
        showMinutes = showAll,
        showSeconds = showAll,
    )

    @Test
    fun `isPast returns true when target is in the past`() {
        val pastModel = modelWithTarget(System.currentTimeMillis() - 100_000L)
        assertTrue(pastModel.isPast)
    }

    @Test
    fun `isPast returns false when target is in the future`() {
        val futureModel = modelWithTarget(System.currentTimeMillis() + 100_000L)
        assertFalse(futureModel.isPast)
    }

    @Test
    fun `computeTimeComponents seconds only when showSeconds true`() {
        val now = System.currentTimeMillis()
        val targetMs = now + 90_000L // +90 seconds = 1 min 30 sec
        val model = modelWithTarget(targetMs)
        val components = model.computeTimeComponents()
        assertEquals(30L, components.seconds)
        assertEquals(1L, components.minutes)
    }

    @Test
    fun `computeTimeComponents seconds zero when showSeconds false`() {
        val now = System.currentTimeMillis()
        val targetMs = now + 90_000L
        val model = DateModel(
            id = 0, targetMs = targetMs, createdAtMs = 0L, description = "test",
            color = 0, notificationEnabled = false, imageUri = null,
            showYears = true, showMonths = true, showWeeks = false, showDays = true,
            showHours = true, showMinutes = true, showSeconds = false,
        )
        val components = model.computeTimeComponents()
        assertEquals(0L, components.seconds)
    }

    @Test
    fun `toEntity round-trips all fields`() {
        val model = DateModel(
            id = 42, targetMs = 1000L, createdAtMs = 500L, description = "hello",
            color = -1, notificationEnabled = true, imageUri = "content://img/1",
            showYears = true, showMonths = false, showWeeks = true, showDays = false,
            showHours = true, showMinutes = false, showSeconds = true,
        )
        val entity = model.toEntity()
        assertEquals(42, entity.id)
        assertEquals(1000L, entity.targetMs)
        assertEquals(500L, entity.createdAtMs)
        assertEquals("hello", entity.description)
        assertEquals(-1, entity.color)
        assertTrue(entity.notificationEnabled)
        assertEquals("content://img/1", entity.imageUri)
        assertTrue(entity.showYears)
        assertFalse(entity.showMonths)
        assertTrue(entity.showWeeks)
        assertFalse(entity.showDays)
        assertTrue(entity.showHours)
        assertFalse(entity.showMinutes)
        assertTrue(entity.showSeconds)
    }
}

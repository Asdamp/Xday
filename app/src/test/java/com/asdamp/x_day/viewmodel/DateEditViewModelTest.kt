package com.asdamp.x_day.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.asdamp.x_day.notification.NotificationScheduler
import com.asdamp.x_day.model.DateModel
import com.asdamp.x_day.repository.DateRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class DateEditViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repo: DateRepository
    private lateinit var scheduler: NotificationScheduler
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun testDate(id: Int = 42) = DateModel(
        id = id, targetMs = 1000L, createdAtMs = 0L, description = "test",
        color = -1, notificationEnabled = false, imageUri = null,
        showYears = true, showMonths = false, showWeeks = false,
        showDays = true, showHours = false, showMinutes = false, showSeconds = false,
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repo = mockk(relaxed = true)
        scheduler = mockk(relaxed = true)
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `isNew is true when no dateId`() {
        val vm = DateEditViewModel(repo, scheduler, context, SavedStateHandle())
        assertTrue(vm.isNew)
    }

    @Test
    fun `isNew is false when dateId provided`() {
        val vm = DateEditViewModel(repo, scheduler, context, SavedStateHandle(mapOf("dateId" to 1)))
        assertFalse(vm.isNew)
    }

    @Test
    fun `save on new date calls createDate`() = runTest {
        val vm = DateEditViewModel(repo, scheduler, context, SavedStateHandle())
        coEvery { repo.createDate(any()) } returns 1L
        vm.save()
        testScheduler.advanceUntilIdle()
        coVerify { repo.createDate(any()) }
        assertTrue(vm.isSaved.value)
    }

    @Test
    fun `save on existing date calls updateDate`() = runTest {
        val date = testDate(42)
        every { repo.getDateById(42) } returns flowOf(date)
        val vm = DateEditViewModel(repo, scheduler, context, SavedStateHandle(mapOf("dateId" to 42)))
        testScheduler.advanceUntilIdle()
        vm.save()
        testScheduler.advanceUntilIdle()
        coVerify { repo.updateDate(any()) }
        assertTrue(vm.isSaved.value)
    }

    @Test
    fun `delete calls deleteDate and sets isSaved`() = runTest {
        val vm = DateEditViewModel(repo, scheduler, context, SavedStateHandle())
        vm.delete()
        testScheduler.advanceUntilIdle()
        coVerify { repo.deleteDate(any()) }
        assertTrue(vm.isSaved.value)
    }

    @Test
    fun `updateDate updates the date state`() = runTest {
        val vm = DateEditViewModel(repo, scheduler, context, SavedStateHandle())
        val newDate = testDate(0).copy(description = "Updated")
        vm.updateDate(newDate)
        assertEquals("Updated", vm.date.value.description)
    }
}

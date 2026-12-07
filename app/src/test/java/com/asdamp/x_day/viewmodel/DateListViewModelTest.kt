package com.asdamp.x_day.viewmodel

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import app.cash.turbine.test
import com.asdamp.x_day.model.DateModel
import com.asdamp.x_day.model.SortMode
import com.asdamp.x_day.preferences.AppPreferences
import com.asdamp.x_day.repository.DateRepository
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class DateListViewModelTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repo: DateRepository
    private lateinit var prefs: AppPreferences

    private fun testDate(id: Int, description: String = "test", targetMs: Long = 1000L) = DateModel(
        id = id, targetMs = targetMs, createdAtMs = 0L, description = description,
        color = id, notificationEnabled = false, imageUri = null,
        showYears = false, showMonths = false, showWeeks = false,
        showDays = true, showHours = false, showMinutes = false, showSeconds = false,
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        repo = mockk(relaxed = true)
        prefs = mockk(relaxed = true)
        every { repo.getAllDates() } returns flowOf(emptyList())
        every { prefs.sortMode } returns flowOf(0)
        every { prefs.sortReversed } returns flowOf(false)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial sortedDates is empty`() = runTest {
        val vm = DateListViewModel(repo, prefs, context)
        // Collect one emission via turbine; the stateIn initial value is emptyList()
        vm.sortedDates.test {
            val first = awaitItem()
            assertTrue(first.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `sortedDates emits sorted by TIME`() = runTest {
        val dates = listOf(testDate(1, targetMs = 3000L), testDate(2, targetMs = 1000L))
        every { repo.getAllDates() } returns flowOf(dates)
        every { prefs.sortMode } returns flowOf(SortMode.TIME.ordinal)
        val vm = DateListViewModel(repo, prefs, context)
        vm.sortedDates.test {
            // Skip the initial empty list (stateIn default)
            val first = awaitItem()
            val result = if (first.isEmpty()) awaitItem() else first
            assertEquals(2, result[0].id) // targetMs 1000 first
            assertEquals(1, result[1].id)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `sortedDates emits sorted alphabetically`() = runTest {
        val dates = listOf(testDate(1, description = "Zebra"), testDate(2, description = "Apple"))
        every { repo.getAllDates() } returns flowOf(dates)
        every { prefs.sortMode } returns flowOf(SortMode.ALPHABETICAL.ordinal)
        val vm = DateListViewModel(repo, prefs, context)
        vm.sortedDates.test {
            // Skip the initial empty list (stateIn default)
            val first = awaitItem()
            val result = if (first.isEmpty()) awaitItem() else first
            assertEquals("Apple", result[0].description)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `deleteDate calls repository`() = runTest {
        val vm = DateListViewModel(repo, prefs, context)
        val date = testDate(1)
        vm.deleteDate(date)
        testScheduler.advanceUntilIdle()
        coVerify { repo.deleteDate(date) }
    }
}

package com.asdamp.x_day.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.asdamp.x_day.databinding.ActivityWidgetConfigBinding
import com.asdamp.x_day.databinding.ItemWidgetConfigDateBinding
import com.asdamp.x_day.model.DateModel
import com.asdamp.x_day.ui.ColorPaletteHelper
import com.asdamp.x_day.ui.isDarkTheme
import com.asdamp.x_day.viewmodel.DateListViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@AndroidEntryPoint
class WidgetSingleConfigActivity : AppCompatActivity() {

    private lateinit var binding: ActivityWidgetConfigBinding
    private val viewModel: DateListViewModel by viewModels()

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityWidgetConfigBinding.inflate(layoutInflater)
        setContentView(binding.root)

        appWidgetId = intent.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        // Must set CANCELED immediately; overridden to OK only on successful pick
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))

        val isDark = isDarkTheme()
        val adapter = ConfigDateAdapter(isDark) { date -> onDateSelected(date) }
        binding.rvDates.layoutManager = LinearLayoutManager(this)
        binding.rvDates.adapter = adapter

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.sortedDates.collect { dates -> adapter.submitList(dates) }
            }
        }
    }

    private fun onDateSelected(date: DateModel) {
        lifecycleScope.launch {
            // Glance 1.0.0 has no public getGlanceId(Int) API.
            // AppWidgetId.hashCode() == appWidgetId since Int.hashCode() is the int itself in JVM.
            val allIds = GlanceAppWidgetManager(this@WidgetSingleConfigActivity)
                .getGlanceIds(XdaySingleWidget::class.java)
            val targetId = allIds.find { it.hashCode() == appWidgetId } ?: allIds.firstOrNull()

            if (targetId != null) {
                updateAppWidgetState(this@WidgetSingleConfigActivity, PreferencesGlanceStateDefinition, targetId) { prefs ->
                    prefs.toMutablePreferences().apply { this[XdaySingleWidget.DATE_ID_KEY] = date.id }
                }
                XdaySingleWidget().update(this@WidgetSingleConfigActivity, targetId)
            }

            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
            finish()
        }
    }

    // ---- adapter ----

    private class ConfigDateAdapter(
        private val isDark: Boolean,
        private val onClick: (DateModel) -> Unit,
    ) : ListAdapter<DateModel, ConfigDateAdapter.VH>(DIFF) {

        private val dateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy").withLocale(Locale.getDefault())

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val b = ItemWidgetConfigDateBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return VH(b)
        }

        override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

        inner class VH(private val b: ItemWidgetConfigDateBinding) : RecyclerView.ViewHolder(b.root) {
            fun bind(date: DateModel) {
                val seedColor = if (date.color == -1) 0xFF6200EE.toInt() else date.color
                val containerColor = ColorPaletteHelper.containerColor(seedColor, isDark)

                val swatchDrawable = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(containerColor)
                }
                b.colorSwatch.background = swatchDrawable

                val dateStr = dateFormatter.format(
                    Instant.ofEpochMilli(date.targetMs).atZone(ZoneId.systemDefault()).toLocalDate()
                )
                b.tvLabel.text = date.description.ifBlank { dateStr }
                b.tvDate.text = dateStr
                b.root.setOnClickListener { onClick(date) }
            }
        }

        companion object {
            private val DIFF = object : DiffUtil.ItemCallback<DateModel>() {
                override fun areItemsTheSame(o: DateModel, n: DateModel) = o.id == n.id
                override fun areContentsTheSame(o: DateModel, n: DateModel) = o == n
            }
        }
    }
}

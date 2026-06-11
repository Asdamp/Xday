package com.asdamp.x_day.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.asdamp.x_day.databinding.ItemDateBinding
import com.asdamp.x_day.model.DateModel
import com.asdamp.x_day.model.TimeComponents

class DateListAdapter(
    private val onItemClick: (DateModel, ItemDateBinding) -> Unit,
) : ListAdapter<DateModel, DateListAdapter.ViewHolder>(DIFF) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemDateBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ViewHolder(private val binding: ItemDateBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(model: DateModel) {
            val context = binding.root.context
            val containerColor = model.resolveContainerColor(context)
            val onContainerColor = model.resolveOnContainerColor(context)

            binding.root.setOnClickListener { onItemClick(model, binding) }
            binding.cardView.setCardBackgroundColor(containerColor)
            binding.cardView.transitionName = "date_card_${model.id}"

            // Label (event name)
            binding.tvLabel.text = model.description.uppercase()
            binding.tvLabel.setTextColor(onContainerColor)

            val tc = model.computeTimeComponents()

            // Ghost number: biggest non-zero enabled unit
            val ghostValue = when {
                model.showYears && tc.years > 0 -> tc.years.toString()
                model.showMonths && tc.months > 0 -> tc.months.toString()
                model.showWeeks && tc.weeks > 0 -> tc.weeks.toString()
                model.showDays && tc.days > 0 -> tc.days.toString()
                model.showHours && tc.hours > 0 -> tc.hours.toString()
                model.showMinutes && tc.minutes > 0 -> tc.minutes.toString()
                model.showSeconds -> tc.seconds.toString()
                else -> ""
            }
            binding.tvGhost.text = ghostValue
            binding.tvGhost.setTextColor(onContainerColor)

            // Countdown: biggest unit with label
            val (countdownText, subtitleText) = buildCountdownTexts(model, tc)
            binding.tvCountdown.text = countdownText
            binding.tvCountdown.setTextColor(onContainerColor)
            binding.tvSubtitle.text = subtitleText
            binding.tvSubtitle.setTextColor(onContainerColor)
            binding.tvSubtitle.alpha = 0.7f
        }

        private fun buildCountdownTexts(model: DateModel, tc: TimeComponents): Pair<String, String> {
            val suffix = if (model.isPast) " fa" else ""

            // Countdown: leading unit + label
            val countdown = when {
                model.showYears && tc.years > 0 -> "${tc.years} anni$suffix"
                model.showMonths && tc.months > 0 -> "${tc.months} mesi$suffix"
                model.showWeeks && tc.weeks > 0 -> "${tc.weeks} settimane$suffix"
                model.showDays && tc.days > 0 -> "${tc.days} giorni$suffix"
                model.showHours && tc.hours > 0 -> "${tc.hours} ore$suffix"
                model.showMinutes && tc.minutes > 0 -> "${tc.minutes} minuti$suffix"
                model.showSeconds -> "${tc.seconds} secondi$suffix"
                else -> "–"
            }

            // Subtitle: secondary breakdown
            val parts = mutableListOf<String>()
            if (model.showYears && tc.years > 0 && model.showMonths) parts.add("${tc.months} mesi")
            if ((model.showMonths && tc.months > 0 || model.showYears && tc.years > 0) && model.showDays && tc.days > 0) parts.add("${tc.days} gg")
            if (model.showHours && tc.hours > 0 && !parts.isEmpty()) parts.add("${tc.hours}h")
            val subtitle = parts.joinToString(" · ")

            return Pair(countdown, subtitle)
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<DateModel>() {
            override fun areItemsTheSame(old: DateModel, new: DateModel) = old.id == new.id
            override fun areContentsTheSame(old: DateModel, new: DateModel) = old == new
        }
    }
}

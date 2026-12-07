package com.asdamp.x_day.ui

import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.asdamp.x_day.R
import com.asdamp.x_day.databinding.ItemDateBinding
import com.asdamp.x_day.model.DateModel
import com.asdamp.x_day.model.buildCountdownTexts
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class DateListAdapter(
    private val onItemClick: (DateModel, ItemDateBinding) -> Unit,
) : ListAdapter<DateModel, DateListAdapter.ViewHolder>(DIFF) {

    private val dateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy")
        .withLocale(java.util.Locale.getDefault())

    /** Called every second from the Fragment to refresh only time text, no animation. */
    fun tick() {
        if (itemCount > 0) notifyItemRangeChanged(0, itemCount, PAYLOAD_TICK)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemDateBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int, payloads: List<Any>) {
        if (payloads.contains(PAYLOAD_TICK)) {
            holder.bindTime(getItem(position))
        } else {
            super.onBindViewHolder(holder, position, payloads)
        }
    }

    inner class ViewHolder(private val binding: ItemDateBinding) :
        RecyclerView.ViewHolder(binding.root) {

        private var onContainerColor: Int = Color.BLACK

        fun bind(model: DateModel) {
            val context = binding.root.context
            val containerColor = model.resolveContainerColor(context)
            onContainerColor = model.resolveOnContainerColor(context)

            binding.root.setOnClickListener { onItemClick(model, binding) }
            binding.cardView.setCardBackgroundColor(containerColor)
            binding.cardView.transitionName = "date_card_${model.id}"

            val dateStr = dateFormatter.format(
                Instant.ofEpochMilli(model.targetMs).atZone(ZoneId.systemDefault()).toLocalDate()
            )
            binding.tvLabel.text = model.description.uppercase().ifBlank { dateStr.uppercase() }
            binding.tvLabel.setTextColor(onContainerColor)
            binding.tvGhost.setTextColor(onContainerColor)
            binding.tvCountdown.setTextColor(onContainerColor)
            binding.tvSubtitle.setTextColor(onContainerColor)
            binding.tvDate.setTextColor(onContainerColor)
            binding.tvDate.text = dateStr

            bindTime(model)
        }

        fun bindTime(model: DateModel) {
            val tc = model.computeTimeComponents()
            binding.tvGhost.text = when {
                model.showYears && tc.years > 0 -> tc.years.toString()
                model.showMonths && tc.months > 0 -> tc.months.toString()
                model.showWeeks && tc.weeks > 0 -> tc.weeks.toString()
                model.showDays && tc.days > 0 -> tc.days.toString()
                model.showHours && tc.hours > 0 -> tc.hours.toString()
                model.showMinutes && tc.minutes > 0 -> tc.minutes.toString()
                model.showSeconds -> tc.seconds.toString()
                else -> ""
            }
            val (countdownText, subtitleText) = model.buildCountdownTexts(itemView.context.resources)
            binding.tvCountdown.text = countdownText
            binding.tvSubtitle.text = subtitleText
        }
    }

    companion object {
        private val PAYLOAD_TICK = Any()

        private val DIFF = object : DiffUtil.ItemCallback<DateModel>() {
            override fun areItemsTheSame(old: DateModel, new: DateModel) = old.id == new.id
            override fun areContentsTheSame(old: DateModel, new: DateModel) = old == new
        }
    }
}

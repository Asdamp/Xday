package com.asdamp.x_day.ui

import android.graphics.drawable.ColorDrawable
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.asdamp.x_day.databinding.ItemDateBinding
import com.asdamp.x_day.model.DateModel
import com.bumptech.glide.Glide

class DateListAdapter(
    private val onItemClick: (DateModel) -> Unit,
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
            binding.root.setOnClickListener { onItemClick(model) }
            binding.tvDescription.text = model.description
            binding.cardView.setCardBackgroundColor(model.color)

            val tc = model.computeTimeComponents()
            val sb = StringBuilder()
            if (model.showYears && tc.years > 0) sb.append("${tc.years}y ")
            if (model.showMonths && tc.months > 0) sb.append("${tc.months}m ")
            if (model.showWeeks && tc.weeks > 0) sb.append("${tc.weeks}w ")
            if (model.showDays && tc.days > 0) sb.append("${tc.days}d ")
            if (model.showHours && tc.hours > 0) sb.append("${tc.hours}h ")
            if (model.showMinutes && tc.minutes > 0) sb.append("${tc.minutes}min ")
            if (model.showSeconds) sb.append("${tc.seconds}s")
            binding.tvCountdown.text = sb.toString().trim()

            if (model.imageUri != null) {
                Glide.with(binding.root.context)
                    .load(model.imageUri)
                    .centerCrop()
                    .into(binding.ivDateImage)
            } else {
                binding.ivDateImage.setImageDrawable(ColorDrawable(model.color))
            }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<DateModel>() {
            override fun areItemsTheSame(old: DateModel, new: DateModel) = old.id == new.id
            override fun areContentsTheSame(old: DateModel, new: DateModel) = old == new
        }
    }
}

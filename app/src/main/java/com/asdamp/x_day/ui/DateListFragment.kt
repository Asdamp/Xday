package com.asdamp.x_day.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.doOnPreDraw
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.FragmentNavigatorExtras
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.asdamp.x_day.R
import com.asdamp.x_day.databinding.FragmentDateListBinding
import com.asdamp.x_day.model.SortMode
import com.asdamp.x_day.viewmodel.DateListViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@AndroidEntryPoint
class DateListFragment : Fragment() {

    private var _binding: FragmentDateListBinding? = null
    private val binding get() = _binding!!

    private val viewModel: DateListViewModel by viewModels()

    private val adapter = DateListAdapter { model, binding ->
        val extras = FragmentNavigatorExtras(
            binding.cardView to "date_card_${model.id}"
        )
        findNavController().navigate(
            R.id.action_dateList_to_editDate,
            android.os.Bundle().apply { putInt("dateId", model.id) },
            null,
            extras
        )
    }

    private var hasAnimatedList = false

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDateListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Wait for RecyclerView items to be laid out before starting the return transition
        postponeEnterTransition()
        binding.recyclerView.doOnPreDraw { startPostponedEnterTransition() }

        binding.recyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerView.adapter = adapter

        binding.recyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                val fab = binding.fab as? com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
                if (dy > 10) fab?.shrink()
                else if (dy < -10) fab?.extend()
            }
        })

        binding.fab.setOnClickListener {
            findNavController().navigate(R.id.action_dateList_to_newDate)
        }

        binding.btnAbout.setOnClickListener {
            findNavController().navigate(R.id.action_dateList_to_about)
        }

        binding.chipGroupSort.setOnCheckedStateChangeListener { _, checkedIds ->
            val mode = when (checkedIds.firstOrNull()) {
                R.id.chipSortAlpha -> SortMode.ALPHABETICAL
                R.id.chipSortColor -> SortMode.COLOR
                else -> SortMode.TIME
            }
            viewModel.setSortMode(mode)
        }

        // Sync chip state with current sort mode
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.sortMode.collect { mode ->
                    val chipId = when (mode) {
                        SortMode.ALPHABETICAL -> R.id.chipSortAlpha
                        SortMode.COLOR -> R.id.chipSortColor
                        SortMode.TIME -> R.id.chipSortTime
                    }
                    if (binding.chipGroupSort.checkedChipId != chipId) {
                        binding.chipGroupSort.check(chipId)
                    }
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.sortedDates.collect { dates ->
                    adapter.submitList(dates)
                    binding.tvEmpty.isVisible = dates.isEmpty()
                    if (dates.isNotEmpty()) animateListEntry()
                }
            }
        }

        // Drives live countdown display independently of data changes
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    delay(1_000L)
                    adapter.tick()
                }
            }
        }
    }

    private fun animateListEntry() {
        if (hasAnimatedList) return
        hasAnimatedList = true
        val recycler = binding.recyclerView
        recycler.post {
            val itemCount = recycler.childCount
            for (i in 0 until itemCount) {
                val child = recycler.getChildAt(i) ?: continue
                child.translationY = 80f
                child.alpha = 0f
                child.animate()
                    .translationY(0f)
                    .alpha(1f)
                    .setStartDelay(i * 80L)
                    .setDuration(400L)
                    .setInterpolator(android.view.animation.OvershootInterpolator(1.1f))
                    .start()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

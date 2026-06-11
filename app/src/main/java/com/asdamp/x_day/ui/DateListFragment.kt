package com.asdamp.x_day.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.core.view.MenuProvider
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

        (requireActivity() as androidx.appcompat.app.AppCompatActivity)
            .setSupportActionBar(binding.toolbar)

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

        requireActivity().addMenuProvider(object : MenuProvider {
            override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) {
                menuInflater.inflate(R.menu.menu_date_list, menu)
            }

            override fun onMenuItemSelected(menuItem: MenuItem): Boolean {
                return when (menuItem.itemId) {
                    R.id.action_sort_time -> { viewModel.setSortMode(SortMode.TIME); true }
                    R.id.action_sort_alpha -> { viewModel.setSortMode(SortMode.ALPHABETICAL); true }
                    R.id.action_sort_color -> { viewModel.setSortMode(SortMode.COLOR); true }
                    R.id.action_about -> { findNavController().navigate(R.id.action_dateList_to_about); true }
                    else -> false
                }
            }
        }, viewLifecycleOwner, Lifecycle.State.RESUMED)

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.sortedDates.collect { dates ->
                    adapter.submitList(dates)
                    binding.tvEmpty.isVisible = dates.isEmpty()
                    if (dates.isNotEmpty()) animateListEntry()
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

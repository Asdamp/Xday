package com.asdamp.x_day.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.asdamp.x_day.BuildConfig
import com.asdamp.x_day.R
import com.asdamp.x_day.databinding.FragmentAboutBinding
import com.asdamp.x_day.model.DateModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.GregorianCalendar

@AndroidEntryPoint
class AboutFragment : Fragment() {

    private var _binding: FragmentAboutBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentAboutBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        setupHero()
        binding.chipGithub.setOnClickListener { open(GITHUB_URL) }
        binding.chipLinkedin.setOnClickListener { open(LINKEDIN_URL) }
        binding.chipEmail.setOnClickListener { sendFeedback() }

        addAction(R.drawable.ic_ms_star, R.string.about_rate) { rate() }
        addAction(R.drawable.ic_ms_share, R.string.about_share) { share() }
        addAction(R.drawable.ic_ms_shield, R.string.about_privacy) { open(PRIVACY_URL) }
        addAction(R.drawable.ic_ms_description, R.string.about_licenses) { showLicenses() }

        binding.tvVersion.text =
            getString(R.string.about_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
    }

    /** Xday counting its own age since the first release, drawn with the list's date card. */
    private fun setupHero() {
        val now = System.currentTimeMillis()
        val hero = DateModel(
            id = 0,
            targetMs = GregorianCalendar(2013, 4, 13).timeInMillis,
            createdAtMs = now,
            description = getString(R.string.about_hero_label),
            color = -1,
            notificationEnabled = false,
            imageUri = null,
            showYears = true,
            showMonths = true,
            showWeeks = false,
            showDays = true,
            showHours = false,
            showMinutes = false,
            showSeconds = false,
        )
        val adapter = DateListAdapter(onItemClick = { _, _ -> })
        binding.rvHero.layoutManager = LinearLayoutManager(requireContext())
        binding.rvHero.adapter = adapter
        adapter.submitList(listOf(hero))
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    delay(60_000)
                    adapter.tick()
                }
            }
        }
    }

    private fun addAction(@DrawableRes icon: Int, @StringRes label: Int, onClick: () -> Unit) {
        val row = layoutInflater.inflate(R.layout.item_about_action, binding.actionList, false) as TextView
        row.setText(label)
        row.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0)
        row.setOnClickListener { onClick() }
        binding.actionList.addView(row)
    }

    private fun rate() {
        val pkg = requireContext().packageName
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")))
        } catch (e: ActivityNotFoundException) {
            open(getString(R.string.play_store_link))
        }
    }

    private fun share() {
        val text = getString(R.string.about_share_text, getString(R.string.play_store_link))
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        startActivity(Intent.createChooser(send, getString(R.string.about_share)))
    }

    private fun sendFeedback() {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$FEEDBACK_EMAIL"))
            .putExtra(Intent.EXTRA_SUBJECT, getString(R.string.about_feedback_subject, BuildConfig.VERSION_NAME))
        launch(intent)
    }

    private fun showLicenses() {
        val web = WebView(requireContext()).apply {
            settings.javaScriptEnabled = false
            loadUrl("file:///android_asset/open_source_licenses.html")
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.about_licenses)
            .setView(web)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private fun open(url: String) = launch(Intent(Intent.ACTION_VIEW, Uri.parse(url)))

    private fun launch(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(requireContext(), R.string.about_no_app, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private companion object {
        const val GITHUB_URL = "https://github.com/asdamp"
        const val LINKEDIN_URL = "https://www.linkedin.com/in/antonio-altieri-4b2544b0"
        const val PRIVACY_URL = "https://github.com/Asdamp/Xday/blob/HEAD/privacy_policy.md"
        const val FEEDBACK_EMAIL = "altieriantonio.dev@gmail.com"
    }
}

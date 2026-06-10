package com.asdamp.x_day.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.fragment.app.Fragment
import com.asdamp.x_day.BuildConfig
import com.asdamp.x_day.R
import com.vansuita.materialabout.builder.AboutBuilder
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class AboutFragment : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val frame = FrameLayout(requireContext())
        val builder = AboutBuilder.with(requireContext())
            .setAppIcon(R.mipmap.ic_launcher)
            .setAppName(R.string.app_name)
            .setPhoto(R.drawable.aa_profile)
            .setCover(R.mipmap.profile_cover)
            .setLinksAnimated(true)
            .setDividerDashGap(13)
            .setName("Antonio Altieri")
            .setSubTitle("Mobile Developer")
            .setLinksColumnsCount(4)
            .addGooglePlayStoreLink(requireContext().getString(R.string.play_store_link))
            .addGitHubLink("asdamp")
            .addLinkedInLink("antonio-altieri-4b2544b0")
            .addEmailLink("altieriantonio.dev@gmail.com")
            .addFiveStarsAction()
            .setVersionNameAsAppSubTitle()
            .addShareAction(R.string.app_name)
            .addUpdateAction()
            .setActionsColumnsCount(2)
            .addFeedbackAction("altieriantonio.dev@gmail.com")
            .setWrapScrollView(true)
            .setShowAsCard(true)
        frame.addView(builder.build())
        return frame
    }
}

package com.asdamp.x_day;

import android.graphics.Color;
import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.github.appintro.AppIntro;
import com.github.appintro.AppIntroFragment;

public class IntroActivity extends AppIntro {
    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        addSlide(AppIntroFragment.newInstance(
                "BENVENUTO IN XDAY",
                "Con Xday potrai sapere quanto tempo manca o è passato da un certo evento",
                R.drawable.ic_launcher_foreground,
                Color.parseColor("#2196F3")
        ));
        addSlide(AppIntroFragment.newInstance(
                "INIZIAMO?",
                "Aggiungi una nuova data nella prossima schermata successiva, e tieni traccia dei tuoi eventi più importanti",
                R.drawable.ic_launcher_foreground,
                Color.parseColor("#4CAF50")
        ));

        setButtonsEnabled(true);
    }

    @Override
    public void onSkipPressed(Fragment currentFragment) {
        super.onSkipPressed(currentFragment);
        finish();
    }

    @Override
    public void onDonePressed(Fragment currentFragment) {
        super.onDonePressed(currentFragment);
        finish();
    }
}

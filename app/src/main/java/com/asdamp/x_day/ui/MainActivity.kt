package com.asdamp.x_day.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.asdamp.x_day.R
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main_new)
    }
}

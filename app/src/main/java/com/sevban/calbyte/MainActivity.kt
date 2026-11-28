package com.sevban.calbyte

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.sevban.calbyte.ui.theme.CalbyteTheme

class MainActivity : ComponentActivity() {
    private val vm: CalorieViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CalbyteTheme {
                CalorieScreen(vm)
            }
        }
    }
}
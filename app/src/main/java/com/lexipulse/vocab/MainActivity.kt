package com.lexipulse.vocab

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.lexipulse.vocab.ui.LexiPulseApp
import com.lexipulse.vocab.ui.viewmodel.LexiPulseViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: LexiPulseViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LexiPulseApp(vm = viewModel)
        }
    }
}

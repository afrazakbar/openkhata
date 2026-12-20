package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.OpenKhataApp
import com.example.ui.OpenKhataViewModel
import com.example.ui.theme.OpenKhataTheme

class MainActivity : ComponentActivity() {
    private val viewModel: OpenKhataViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel.handleAuthDeepLink(intent?.data)
        setContent {
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            OpenKhataTheme(themeMode = themeMode) {
                OpenKhataApp(vm = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleAuthDeepLink(intent.data)
    }
}

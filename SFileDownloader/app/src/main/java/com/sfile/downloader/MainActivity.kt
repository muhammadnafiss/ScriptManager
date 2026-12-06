package com.sfile.downloader

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sfile.downloader.ui.MainScreen
import com.sfile.downloader.ui.SFileViewModel
import com.sfile.downloader.ui.theme.SFileDownloaderTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SFileDownloaderTheme {
                val vm: SFileViewModel = viewModel()
                MainScreen(viewModel = vm)
            }
        }
    }
}

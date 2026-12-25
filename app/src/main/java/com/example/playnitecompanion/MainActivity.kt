package com.example.playnitecompanion

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.example.playnitecompanion.ui.LibraryViewModel
import com.example.playnitecompanion.ui.PlayniteApp
import com.example.playnitecompanion.ui.theme.PlayniteCompanionTheme

class MainActivity : ComponentActivity() {
    private val viewModel: LibraryViewModel by viewModels {
        LibraryViewModel.factory((application as PlayniteApplication).container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PlayniteCompanionTheme {
                PlayniteApp(viewModel)
            }
        }
    }
}

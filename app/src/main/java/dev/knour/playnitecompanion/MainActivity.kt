package dev.knour.playnitecompanion

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import dev.knour.playnitecompanion.ui.LibraryViewModel
import dev.knour.playnitecompanion.ui.PlayniteApp
import dev.knour.playnitecompanion.ui.theme.PlayniteCompanionTheme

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

package dev.knour.playnitecompanion.ui.detail

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.knour.playnitecompanion.data.model.Game
import dev.knour.playnitecompanion.data.model.Platform
import dev.knour.playnitecompanion.data.model.Source
import dev.knour.playnitecompanion.ui.GameActionState
import dev.knour.playnitecompanion.ui.GameDetailUiState
import dev.knour.playnitecompanion.ui.theme.PlayniteCompanionTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GameDetailScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun game(installed: Boolean) = Game(
        id = "hades",
        name = "Hades",
        source = Source(name = "Steam"),
        platforms = listOf(Platform(name = "PC (Windows)")),
        playtimeSeconds = 7200.0,
        installDir = if (installed) "C:\\Games\\Hades" else null,
        isInstalledFromServer = installed,
    )

    @Test
    fun uninstalledGameDisablesPlayAndEnablesInstall() {
        composeRule.setContent {
            PlayniteCompanionTheme {
                GameDetailScreen(
                    game = game(installed = false),
                    coverUrl = null,
                    isFavorite = false,
                    detailState = GameDetailUiState.Idle,
                    actionState = GameActionState.Idle,
                    onBack = {},
                    onToggleFavorite = {},
                    onRetryDetail = {},
                    onLaunch = {},
                    onInstall = {},
                    onDismissAction = {},
                )
            }
        }

        composeRule.onNodeWithText("Play on PC").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithText("Install on PC").performScrollTo().assertIsEnabled()
        composeRule.onNodeWithText("This game is not installed on your PC. Use Install on PC first.")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun installedGameEnablesPlayAndDisablesInstall() {
        var launches = 0
        composeRule.setContent {
            PlayniteCompanionTheme {
                GameDetailScreen(
                    game = game(installed = true),
                    coverUrl = null,
                    isFavorite = false,
                    detailState = GameDetailUiState.Idle,
                    actionState = GameActionState.Idle,
                    onBack = {},
                    onToggleFavorite = {},
                    onRetryDetail = {},
                    onLaunch = { launches++ },
                    onInstall = {},
                    onDismissAction = {},
                )
            }
        }

        composeRule.onNodeWithText("Play on PC")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
        composeRule.onNodeWithText("Install on PC").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithText("This game is not installed on your PC. Use Install on PC first.")
            .assertDoesNotExist()
        assertEquals(1, launches)
    }
}
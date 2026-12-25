package com.example.playnitecompanion.ui.stats

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.playnitecompanion.data.model.Game
import com.example.playnitecompanion.data.model.Platform
import com.example.playnitecompanion.data.model.Source
import com.example.playnitecompanion.domain.LibraryStats
import com.example.playnitecompanion.domain.libraryStats
import com.example.playnitecompanion.ui.theme.PlayniteCompanionTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StatsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleGame(
        id: String,
        name: String,
        playtimeSeconds: Double,
    ): Game = Game(
        id = id,
        name = name,
        source = Source(name = "Steam"),
        platforms = listOf(Platform(name = "PC (Windows)")),
        playtimeSeconds = playtimeSeconds,
        installDir = "C:\\Games\\$name",
    )

    private fun sampleStats(): LibraryStats = listOf(
        sampleGame(id = "hades", name = "Hades", playtimeSeconds = 7200.0),
        sampleGame(id = "celeste", name = "Celeste", playtimeSeconds = 3600.0),
    ).libraryStats(topGamesLimit = 10)

    private fun setStatsContent(
        stats: LibraryStats,
        onBack: () -> Unit = {},
        onOpenGame: (String) -> Unit = { _ -> },
    ) {
        composeRule.setContent {
            PlayniteCompanionTheme {
                StatsScreen(
                    stats = stats,
                    onBack = onBack,
                    onOpenGame = onOpenGame,
                )
            }
        }
    }

    @Test
    fun showsSummaryAndSections() {
        setStatsContent(sampleStats())

        composeRule.onNodeWithText("Library statistics").assertIsDisplayed()
        composeRule.onNodeWithText("Games").assertIsDisplayed()
        composeRule.onNodeWithText("Installed").assertIsDisplayed()
        composeRule.onNodeWithText("Played").assertIsDisplayed()
        composeRule.onNodeWithText("Total playtime").assertIsDisplayed()
        composeRule.onNodeWithText("By source").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Most played").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Hades").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithText("Steam")[0].performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("2.0 h").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun clickingTopGameOpensIt() {
        var openedGame: String? = null
        setStatsContent(
            stats = sampleStats(),
            onOpenGame = { openedGame = it },
        )

        composeRule.onNodeWithText("Hades")
            .performScrollTo()
            .assertHasClickAction()
            .performClick()
        assertEquals("hades", openedGame)
    }

    @Test
    fun clickingBackInvokesCallback() {
        var backCount = 0
        setStatsContent(
            stats = sampleStats(),
            onBack = { backCount++ },
        )

        composeRule.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, backCount)
    }

    @Test
    fun emptyStats() {
        setStatsContent(LibraryStats.EMPTY)

        composeRule.onNodeWithText("Library statistics").assertIsDisplayed()
        composeRule.onNodeWithText("No source data yet.")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("No playtime recorded yet.")
            .performScrollTo()
            .assertIsDisplayed()
    }
}

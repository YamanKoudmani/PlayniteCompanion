package dev.knour.playnitecompanion.data.model

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class GameSortMetadataTest {

    @Test
    fun parsesBridgeSortMetadataFields() {
        val game = Json { ignoreUnknownKeys = true }.decodeFromString<Game>(
            """
            {
              "Id": "g1",
              "Name": "Hades",
              "Added": 1700000000000,
              "ReleaseDate": {"Year": 2020, "Month": 9, "Day": 17},
              "CriticScore": 94,
              "CommunityScore": 91,
              "UserScore": 8,
              "HltbSeconds": 85050
            }
            """.trimIndent(),
        )

        assertEquals(1700000000000L, game.addedAtMillis)
        assertEquals(20200917, game.releaseDateSortKey)
        assertEquals(94, game.criticScore)
        assertEquals(91, game.communityScore)
        assertEquals(8, game.userScore)
        assertEquals(85050L, game.hltbSeconds)
    }
}

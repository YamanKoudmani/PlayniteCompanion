package com.example.playnitecompanion.ui.stats

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.playnitecompanion.R
import com.example.playnitecompanion.data.model.Game
import com.example.playnitecompanion.domain.LibraryStats
import com.example.playnitecompanion.domain.SourceStat
import com.example.playnitecompanion.domain.formatPlaytime
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    stats: LibraryStats,
    onBack: () -> Unit,
    onOpenGame: (String) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.stats_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            ) {
                SummarySection(stats = stats)

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = stringResource(R.string.stats_by_source),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(8.dp))
                SourceBreakdownCard(sources = stats.bySource)

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = stringResource(R.string.stats_most_played),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(8.dp))
                TopGamesCard(
                    games = stats.topGames,
                    onOpenGame = onOpenGame,
                )

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun SummarySection(stats: LibraryStats) {
    val installedPercent = libraryPercent(stats.installedGames, stats.totalGames)
    val playedPercent = libraryPercent(stats.playedGames, stats.totalGames)
    val averagePlaytime = if (stats.playedGames > 0) {
        formatPlaytime(stats.totalPlaytimeHours / stats.playedGames)
    } else {
        stringResource(R.string.stats_zero_hours)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SummaryRow {
            StatCard(
                label = stringResource(R.string.stats_label_games),
                value = formatCount(stats.totalGames),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            StatCard(
                label = stringResource(R.string.stats_label_installed),
                value = formatCount(stats.installedGames),
                supportingText = stringResource(
                    R.string.stats_percent_of_library,
                    installedPercent,
                ),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }

        SummaryRow {
            StatCard(
                label = stringResource(R.string.stats_label_played),
                value = formatCount(stats.playedGames),
                supportingText = stringResource(
                    R.string.stats_percent_of_library,
                    playedPercent,
                ),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            StatCard(
                label = stringResource(R.string.stats_label_total_playtime),
                value = formatPlaytime(stats.totalPlaytimeHours),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }

        SummaryRow {
            StatCard(
                label = stringResource(R.string.stats_label_avg_played_game),
                value = averagePlaytime,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            StatCard(
                label = stringResource(R.string.stats_label_sources),
                value = formatCount(stats.bySource.size),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun SummaryRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (supportingText != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = supportingText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SourceBreakdownCard(sources: List<SourceStat>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        if (sources.isEmpty()) {
            Text(
                text = stringResource(R.string.stats_no_source_data),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val maxCount = sources.maxOfOrNull { it.gameCount } ?: 0
            Column(modifier = Modifier.fillMaxWidth()) {
                sources.forEachIndexed { index, source ->
                    SourceRow(source = source, maxCount = maxCount)
                    if (index < sources.lastIndex) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SourceRow(
    source: SourceStat,
    maxCount: Int,
) {
    val fraction = if (maxCount > 0) {
        (source.gameCount.toFloat() / maxCount.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = source.source,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = formatGameCount(source.gameCount),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
        if (source.playtimeHours > 0.0) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(
                    R.string.stats_source_playtime_played,
                    formatPlaytime(source.playtimeHours),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TopGamesCard(
    games: List<Game>,
    onOpenGame: (String) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        if (games.isEmpty()) {
            Text(
                text = stringResource(R.string.stats_no_playtime),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Column(modifier = Modifier.fillMaxWidth()) {
                games.forEachIndexed { index, game ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenGame(game.id) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.stats_top_game_rank, index + 1),
                            modifier = Modifier.widthIn(min = 28.dp),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = game.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = game.sourceName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = formatPlaytime(game.playtimeHours),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                    if (index < games.lastIndex) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                    }
                }
            }
        }
    }
}

private fun formatCount(count: Int): String =
    String.format(Locale.US, "%,d", count)

@Composable
private fun formatGameCount(gameCount: Int): String = pluralStringResource(
    R.plurals.stats_game_count,
    gameCount,
    formatCount(gameCount),
)

private fun libraryPercent(part: Int, total: Int): Int {
    if (total <= 0) return 0
    return ((part.toDouble() / total.toDouble()) * 100.0)
        .roundToInt()
        .coerceIn(0, 100)
}

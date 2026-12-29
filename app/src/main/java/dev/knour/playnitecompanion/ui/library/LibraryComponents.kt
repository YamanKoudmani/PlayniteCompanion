@file:OptIn(ExperimentalMaterial3Api::class)

package dev.knour.playnitecompanion.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import dev.knour.playnitecompanion.R
import dev.knour.playnitecompanion.data.model.Game
import dev.knour.playnitecompanion.domain.LibraryFilter
import dev.knour.playnitecompanion.domain.LibraryStats
import dev.knour.playnitecompanion.domain.SortOrder
import dev.knour.playnitecompanion.domain.formatPlaytime
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun LibrarySearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
        singleLine = true,
        placeholder = { Text(stringResource(R.string.library_search_placeholder)) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
            )
        },
        trailingIcon = if (query.isNotBlank()) {
            {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.cd_clear_search),
                    )
                }
            }
        } else {
            null
        },
        shape = MaterialTheme.shapes.extraLarge,
    )
}

@Composable
internal fun LibraryFilterRow(
    filter: LibraryFilter,
    availableSources: List<String>,
    availablePlatforms: List<String>,
    genre: String?,
    tag: String?,
    playedOnly: Boolean,
    unplayedOnly: Boolean,
    availableGenres: List<String>,
    availableTags: List<String>,
    gridView: Boolean,
    onSourceChange: (String?) -> Unit,
    onPlatformChange: (String?) -> Unit,
    onGenreChange: (String?) -> Unit,
    onTagChange: (String?) -> Unit,
    onInstalledOnlyChange: (Boolean) -> Unit,
    onPlayedOnlyChange: (Boolean) -> Unit,
    onUnplayedOnlyChange: (Boolean) -> Unit,
    onFavoritesOnlyChange: (Boolean) -> Unit,
    onSortChange: (SortOrder) -> Unit,
    onToggleViewMode: () -> Unit,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeGenre = filter.genre ?: genre
    val activeTag = filter.tag ?: tag
    val playedOnlySelected = filter.playedOnly || playedOnly
    val unplayedOnlySelected = filter.unplayedOnly || unplayedOnly
    val hasActiveFilters = filter.query.isNotBlank() ||
        filter.source != null ||
        filter.platform != null ||
        filter.genre != null ||
        filter.tag != null ||
        filter.installedOnly ||
        filter.playedOnly ||
        filter.unplayedOnly ||
        filter.favoritesOnly ||
        activeGenre != null ||
        activeTag != null ||
        playedOnlySelected ||
        unplayedOnlySelected

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(
            selected = filter.installedOnly,
            onClick = { onInstalledOnlyChange(!filter.installedOnly) },
            label = { Text(stringResource(R.string.library_installed)) },
        )
        FilterChip(
            selected = filter.favoritesOnly,
            onClick = { onFavoritesOnlyChange(!filter.favoritesOnly) },
            label = { Text(stringResource(R.string.library_filter_favorites)) },
        )
        FilterChip(
            selected = playedOnlySelected,
            onClick = { onPlayedOnlyChange(!playedOnlySelected) },
            label = { Text(stringResource(R.string.lf_filter_played)) },
        )
        FilterChip(
            selected = unplayedOnlySelected,
            onClick = { onUnplayedOnlyChange(!unplayedOnlySelected) },
            label = { Text(stringResource(R.string.lf_filter_unplayed)) },
        )
        val allSourcesLabel = stringResource(R.string.library_all_sources)
        MenuFilterChip(
            label = filter.source ?: stringResource(R.string.library_filter_source),
            selected = filter.source != null,
            options = listOf<String?>(null) + availableSources,
            optionLabel = { option -> option ?: allSourcesLabel },
            isOptionSelected = { option -> option == filter.source },
            onOptionSelected = onSourceChange,
        )
        val allPlatformsLabel = stringResource(R.string.library_all_platforms)
        MenuFilterChip(
            label = filter.platform ?: stringResource(R.string.library_filter_platform),
            selected = filter.platform != null,
            options = listOf<String?>(null) + availablePlatforms,
            optionLabel = { option -> option ?: allPlatformsLabel },
            isOptionSelected = { option -> option == filter.platform },
            onOptionSelected = onPlatformChange,
        )
        if (availableGenres.isNotEmpty() || activeGenre != null) {
            val allGenresLabel = stringResource(R.string.lf_all_genres)
            MenuFilterChip(
                label = activeGenre ?: stringResource(R.string.lf_filter_genre),
                selected = activeGenre != null,
                options = listOf<String?>(null) + availableGenres,
                optionLabel = { option -> option ?: allGenresLabel },
                isOptionSelected = { option -> option == activeGenre },
                onOptionSelected = onGenreChange,
            )
        }
        if (availableTags.isNotEmpty() || activeTag != null) {
            val allTagsLabel = stringResource(R.string.lf_all_tags)
            MenuFilterChip(
                label = activeTag ?: stringResource(R.string.lf_filter_tag),
                selected = activeTag != null,
                options = listOf<String?>(null) + availableTags,
                optionLabel = { option -> option ?: allTagsLabel },
                isOptionSelected = { option -> option == activeTag },
                onOptionSelected = onTagChange,
            )
        }
        val sortLabels = mapOf(
            SortOrder.NAME_ASC to sortOrderLabel(SortOrder.NAME_ASC),
            SortOrder.PLAYTIME_DESC to sortOrderLabel(SortOrder.PLAYTIME_DESC),
            SortOrder.RECENTLY_PLAYED_DESC to sortOrderLabel(SortOrder.RECENTLY_PLAYED_DESC),
            SortOrder.SOURCE_ASC to sortOrderLabel(SortOrder.SOURCE_ASC),
        )
        MenuFilterChip(
            label = stringResource(R.string.lf_sort_prefix, sortLabels.getValue(filter.sort)),
            selected = true,
            options = SortOrder.entries,
            optionLabel = { sort -> sortLabels.getValue(sort) },
            isOptionSelected = { sort -> sort == filter.sort },
            onOptionSelected = onSortChange,
        )
        TextButton(onClick = onToggleViewMode) {
            Text(
                if (gridView) {
                    stringResource(R.string.library_view_list)
                } else {
                    stringResource(R.string.library_view_grid)
                },
            )
        }
        if (hasActiveFilters) {
            TextButton(onClick = onClearFilters) {
                Text(stringResource(R.string.library_clear))
            }
        }
    }
}

@Composable
private fun <T> MenuFilterChip(
    label: String,
    selected: Boolean,
    options: List<T>,
    optionLabel: (T) -> String,
    isOptionSelected: (T) -> Boolean,
    onOptionSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        FilterChip(
            selected = selected,
            onClick = { expanded = true },
            label = {
                Text(
                    text = label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            options.forEach { option ->
                val optionSelected = isOptionSelected(option)
                DropdownMenuItem(
                    text = {
                        Text(
                            text = optionLabel(option),
                            fontWeight = if (optionSelected) {
                                FontWeight.SemiBold
                            } else {
                                FontWeight.Normal
                            },
                        )
                    },
                    onClick = {
                        expanded = false
                        onOptionSelected(option)
                    },
                )
            }
        }
    }
}

@Composable
internal fun LibraryStatsHeader(
    stats: LibraryStats,
    modifier: Modifier = Modifier,
) {
    Text(
        text = stringResource(
            R.string.library_stats_header,
            formatCount(stats.totalGames),
            formatCount(stats.installedGames),
            formatPlaytime(stats.totalPlaytimeHours),
        ),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
    )
}

private fun formatCount(value: Int): String = String.format(Locale.US, "%,d", value)

@Composable
internal fun OfflineLibraryBanner(
    lastUpdatedMillis: Long?,
    modifier: Modifier = Modifier,
) {
    val formattedLastUpdated = remember(lastUpdatedMillis) {
        lastUpdatedMillis?.let { millis ->
            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                .format(Date(millis))
        }
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(
                text = stringResource(R.string.library_offline_title),
                style = MaterialTheme.typography.titleSmall,
            )
            if (formattedLastUpdated != null) {
                Text(
                    text = stringResource(R.string.library_last_updated, formattedLastUpdated),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                )
            }
        }
    }
}

@Composable
internal fun LibraryErrorBanner(
    message: String,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    canWakePc: Boolean,
    isWakingPc: Boolean,
    onWakePc: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 4.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onDismiss,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                ) {
                    Text(stringResource(R.string.library_dismiss))
                }
                if (canWakePc) {
                    TextButton(
                        onClick = onWakePc,
                        enabled = !isWakingPc,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            disabledContentColor = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.6f),
                        ),
                    ) {
                        if (isWakingPc) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                strokeWidth = 2.dp,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.lf_waking_pc))
                        } else {
                            Text(stringResource(R.string.lf_wake_pc))
                        }
                    }
                }
                TextButton(
                    onClick = onRetry,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                ) {
                    Text(stringResource(R.string.library_retry))
                }
            }
        }
    }
}

@Composable
internal fun NoMatchingGames(
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.library_no_matches),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        TextButton(onClick = onClearFilters) {
            Text(stringResource(R.string.library_clear_filters))
        }
    }
}

@Composable
internal fun LibraryLoadingState(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            CircularProgressIndicator()
            Text(
                text = stringResource(R.string.library_loading),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
internal fun LibraryErrorState(
    message: String,
    onRetry: () -> Unit,
    canWakePc: Boolean,
    isWakingPc: Boolean,
    onWakePc: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(48.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Button(onClick = onRetry) {
                Text(stringResource(R.string.library_retry))
            }
            if (canWakePc) {
                OutlinedButton(
                    onClick = onWakePc,
                    enabled = !isWakingPc,
                ) {
                    if (isWakingPc) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.lf_waking_pc))
                    } else {
                        Text(stringResource(R.string.lf_wake_pc))
                    }
                }
            } else {
                Text(
                    text = stringResource(R.string.lf_wake_pc_required),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
internal fun LibraryEmptyState(
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.library_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Button(onClick = onRefresh) {
                Text(stringResource(R.string.library_refresh))
            }
        }
    }
}

@Composable
internal fun GameGridCard(
    game: Game,
    coverUrl: String?,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                if (coverUrl != null) {
                    AsyncImage(
                        model = coverUrl,
                        contentDescription = stringResource(R.string.cd_game_cover, game.name),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    CoverPlaceholder(
                        name = game.name,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                FavoriteIconButton(
                    isFavorite = isFavorite,
                    gameName = game.name,
                    onToggleFavorite = onToggleFavorite,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp),
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Text(
                    text = game.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(
                        R.string.library_game_source_playtime,
                        game.sourceName,
                        formatPlaytime(game.playtimeHours),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun GameListRow(
    game: Game,
    coverUrl: String?,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(width = 56.dp, height = 84.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (coverUrl != null) {
                    AsyncImage(
                        model = coverUrl,
                        contentDescription = stringResource(R.string.cd_game_cover, game.name),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = firstLetterOf(game.name),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = game.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(
                        R.string.library_game_source_platform,
                        game.sourceName,
                        game.platformName,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(
                        R.string.library_playtime_played,
                        formatPlaytime(game.playtimeHours),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (game.isInstalled) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.library_installed),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(4.dp))
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = if (isFavorite) {
                        stringResource(R.string.remove_favorite, game.name)
                    } else {
                        stringResource(R.string.add_favorite, game.name)
                    },
                    tint = if (isFavorite) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

@Composable
private fun CoverPlaceholder(
    name: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = firstLetterOf(name),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun FavoriteIconButton(
    isFavorite: Boolean,
    gameName: String,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(
        onClick = onToggleFavorite,
        modifier = modifier,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
            modifier = Modifier.size(32.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = if (isFavorite) {
                        stringResource(R.string.remove_favorite, gameName)
                    } else {
                        stringResource(R.string.add_favorite, gameName)
                    },
                    tint = if (isFavorite) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun sortOrderLabel(sort: SortOrder): String = stringResource(
    when (sort) {
        SortOrder.NAME_ASC -> R.string.sort_name_asc
        SortOrder.PLAYTIME_DESC -> R.string.sort_most_played
        SortOrder.RECENTLY_PLAYED_DESC -> R.string.lf_sort_recently_played
        SortOrder.SOURCE_ASC -> R.string.sort_source
    },
)

@Composable
private fun firstLetterOf(name: String): String =
    name.trim().firstOrNull()?.uppercaseChar()?.toString()
        ?: stringResource(R.string.library_cover_fallback_letter)

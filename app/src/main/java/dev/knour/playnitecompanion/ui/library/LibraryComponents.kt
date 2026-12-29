@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package dev.knour.playnitecompanion.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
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
import dev.knour.playnitecompanion.domain.SortDirection
import dev.knour.playnitecompanion.domain.SortField
import dev.knour.playnitecompanion.domain.activeFilterCount
import dev.knour.playnitecompanion.domain.formatPlaytime
import dev.knour.playnitecompanion.domain.hasActiveFilters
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
internal fun LibraryFilterToolbar(
    filter: LibraryFilter,
    gridView: Boolean,
    onOpenFilters: () -> Unit,
    onOpenSort: () -> Unit,
    onToggleViewMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeCount = filter.activeFilterCount()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilledTonalButton(
            onClick = onOpenFilters,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_filter_list),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.library_filters),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (activeCount > 0) {
                Spacer(Modifier.width(6.dp))
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    Text(
                        text = activeCount.toString(),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        FilledTonalButton(
            onClick = onOpenSort,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_sort),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.lf_sort_button),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        TextButton(onClick = onToggleViewMode) {
            Text(
                if (gridView) {
                    stringResource(R.string.library_view_list)
                } else {
                    stringResource(R.string.library_view_grid)
                },
            )
        }
    }
}

@Composable
internal fun LibraryFilterSheet(
    filter: LibraryFilter,
    availableSources: List<String>,
    availableGenres: List<String>,
    availableTags: List<String>,
    resultCount: Int,
    onDismiss: () -> Unit,
    onSourceToggle: (String) -> Unit,
    onGenreToggle: (String) -> Unit,
    onTagToggle: (String) -> Unit,
    onInstalledOnlyChange: (Boolean) -> Unit,
    onPlayedOnlyChange: (Boolean) -> Unit,
    onUnplayedOnlyChange: (Boolean) -> Unit,
    onFavoritesOnlyChange: (Boolean) -> Unit,
    onClearFilters: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.library_filter_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = pluralStringResource(
                            R.plurals.lf_filter_match_count,
                            resultCount,
                            resultCount,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (filter.hasActiveFilters()) {
                    TextButton(onClick = onClearFilters) {
                        Text(stringResource(R.string.library_clear_filters))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
            ) {
                FilterSectionTitle(stringResource(R.string.lf_filter_status))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    FilterOptionChip(
                        label = stringResource(R.string.library_installed),
                        selected = filter.installedOnly,
                        onClick = { onInstalledOnlyChange(!filter.installedOnly) },
                    )
                    FilterOptionChip(
                        label = stringResource(R.string.library_filter_favorites),
                        selected = filter.favoritesOnly,
                        onClick = { onFavoritesOnlyChange(!filter.favoritesOnly) },
                    )
                    FilterOptionChip(
                        label = stringResource(R.string.lf_filter_played),
                        selected = filter.playedOnly,
                        onClick = { onPlayedOnlyChange(!filter.playedOnly) },
                    )
                    FilterOptionChip(
                        label = stringResource(R.string.lf_filter_unplayed),
                        selected = filter.unplayedOnly,
                        onClick = { onUnplayedOnlyChange(!filter.unplayedOnly) },
                    )
                }
                if (availableSources.isNotEmpty()) {
                    FilterOptionSection(
                        title = stringResource(R.string.library_filter_source),
                        options = availableSources,
                        selected = filter.sources,
                        onToggle = onSourceToggle,
                    )
                }
                if (availableGenres.isNotEmpty()) {
                    FilterOptionSection(
                        title = stringResource(R.string.lf_filter_genre),
                        options = availableGenres,
                        selected = filter.genres,
                        onToggle = onGenreToggle,
                    )
                }
                if (availableTags.isNotEmpty()) {
                    FilterOptionSection(
                        title = stringResource(R.string.lf_filter_tag),
                        options = availableTags,
                        selected = filter.tags,
                        onToggle = onTagToggle,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
            ) {
                Text(
                    text = pluralStringResource(
                        R.plurals.lf_filter_show_count,
                        resultCount,
                        resultCount,
                    ),
                )
            }
        }
    }
}

@Composable
internal fun LibrarySortSheet(
    filter: LibraryFilter,
    resultCount: Int,
    onDismiss: () -> Unit,
    onSortFieldChange: (SortField) -> Unit,
    onSortDirectionChange: (SortDirection) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val fieldLabel = sortFieldLabel(filter.sortField)
    val directionLabel = sortDirectionLabel(filter.sortDirection)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        ) {
            Text(
                text = stringResource(R.string.lf_sort_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "$fieldLabel · $directionLabel",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
            ) {
                FilterSectionTitle(stringResource(R.string.lf_sort_by))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    SortField.entries.forEach { field ->
                        FilterOptionChip(
                            label = sortFieldLabel(field),
                            selected = filter.sortField == field,
                            onClick = { onSortFieldChange(field) },
                        )
                    }
                }
                FilterSectionTitle(stringResource(R.string.lf_sort_direction))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    FilterOptionChip(
                        label = stringResource(R.string.lf_sort_ascending),
                        selected = filter.sortDirection == SortDirection.ASCENDING,
                        onClick = { onSortDirectionChange(SortDirection.ASCENDING) },
                    )
                    FilterOptionChip(
                        label = stringResource(R.string.lf_sort_descending),
                        selected = filter.sortDirection == SortDirection.DESCENDING,
                        onClick = { onSortDirectionChange(SortDirection.DESCENDING) },
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = sortDirectionHint(filter.sortField, filter.sortDirection),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
            ) {
                Text(
                    text = pluralStringResource(
                        R.plurals.lf_filter_show_count,
                        resultCount,
                        resultCount,
                    ),
                )
            }
        }
    }
}

@Composable
private fun FilterOptionSection(
    title: String,
    options: List<String>,
    selected: Set<String>,
    onToggle: (String) -> Unit,
) {
    FilterSectionTitle(title)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        options.forEach { option ->
            FilterOptionChip(
                label = option,
                selected = option in selected,
                onClick = { onToggle(option) },
            )
        }
    }
}

@Composable
private fun FilterSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
    )
}

@Composable
private fun FilterOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        leadingIcon = if (selected) {
            {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            }
        } else {
            null
        },
    )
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
private fun sortFieldLabel(field: SortField): String = stringResource(
    when (field) {
        SortField.NAME -> R.string.sort_name_asc
        SortField.PLAYTIME -> R.string.sort_most_played
        SortField.RECENTLY_PLAYED -> R.string.sort_recently_played
        SortField.RECENTLY_ADDED -> R.string.sort_recently_added
        SortField.RELEASE_DATE -> R.string.sort_release_date
        SortField.CRITIC_SCORE -> R.string.sort_critic_score
        SortField.COMMUNITY_SCORE -> R.string.sort_community_score
        SortField.USER_SCORE -> R.string.sort_user_score
        SortField.HLTB -> R.string.sort_hltb
        SortField.SOURCE -> R.string.sort_source
    },
)

@Composable
private fun sortDirectionLabel(direction: SortDirection): String = stringResource(
    when (direction) {
        SortDirection.ASCENDING -> R.string.lf_sort_ascending
        SortDirection.DESCENDING -> R.string.lf_sort_descending
    },
)

@Composable
private fun sortDirectionHint(field: SortField, direction: SortDirection): String = stringResource(
    when (field) {
        SortField.NAME -> if (direction == SortDirection.ASCENDING) R.string.lf_sort_hint_name_asc else R.string.lf_sort_hint_name_desc
        SortField.PLAYTIME -> if (direction == SortDirection.ASCENDING) R.string.lf_sort_hint_playtime_asc else R.string.lf_sort_hint_playtime_desc
        SortField.RECENTLY_PLAYED -> if (direction == SortDirection.ASCENDING) R.string.lf_sort_hint_recently_played_asc else R.string.lf_sort_hint_recently_played_desc
        SortField.RECENTLY_ADDED -> if (direction == SortDirection.ASCENDING) R.string.lf_sort_hint_recently_added_asc else R.string.lf_sort_hint_recently_added_desc
        SortField.RELEASE_DATE -> if (direction == SortDirection.ASCENDING) R.string.lf_sort_hint_release_date_asc else R.string.lf_sort_hint_release_date_desc
        SortField.CRITIC_SCORE, SortField.COMMUNITY_SCORE, SortField.USER_SCORE ->
            if (direction == SortDirection.ASCENDING) R.string.lf_sort_hint_score_asc else R.string.lf_sort_hint_score_desc
        SortField.HLTB -> if (direction == SortDirection.ASCENDING) R.string.lf_sort_hint_hltb_asc else R.string.lf_sort_hint_hltb_desc
        SortField.SOURCE -> if (direction == SortDirection.ASCENDING) R.string.lf_sort_hint_name_asc else R.string.lf_sort_hint_name_desc
    },
)

@Composable
private fun firstLetterOf(name: String): String =
    name.trim().firstOrNull()?.uppercaseChar()?.toString()
        ?: stringResource(R.string.library_cover_fallback_letter)

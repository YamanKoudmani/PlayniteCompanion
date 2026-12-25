package dev.knour.playnitecompanion.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import dev.knour.playnitecompanion.R
import dev.knour.playnitecompanion.data.model.Game
import dev.knour.playnitecompanion.data.model.GameDetail
import dev.knour.playnitecompanion.domain.formatPlaytime
import dev.knour.playnitecompanion.ui.GameActionState
import dev.knour.playnitecompanion.ui.GameDetailUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GameDetailScreen(
    game: Game,
    coverUrl: String?,
    isFavorite: Boolean,
    detailState: GameDetailUiState,
    actionState: GameActionState,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRetryDetail: () -> Unit,
    onLaunch: () -> Unit,
    onInstall: () -> Unit,
    onDismissAction: () -> Unit,
) {
    val loadedDetail = (detailState as? GameDetailUiState.Success)?.detail
    val isInstalled = loadedDetail?.isInstalled ?: game.isInstalled
    val unknownName = stringResource(R.string.detail2_unknown)

    val badgeSourceName = game.sourceName.takeUnless { it == Game.UNKNOWN } ?: unknownName
    val badgePlatformName = game.platformName.takeUnless { it == Game.UNKNOWN } ?: unknownName

    val playtimeHours = loadedDetail?.playtimeSeconds?.let { it / 3600.0 } ?: game.playtimeHours
    val sourceName = (
        loadedDetail?.sourceName?.takeUnless { it == Game.UNKNOWN }
            ?: game.sourceName
        ).takeUnless { it == Game.UNKNOWN } ?: unknownName
    val platformName = (
        loadedDetail?.platformName?.takeUnless { it == Game.UNKNOWN }
            ?: game.platformName
        ).takeUnless { it == Game.UNKNOWN } ?: unknownName
    val rawInstallDirectory = loadedDetail?.installDir?.takeIf { it.isNotBlank() }
        ?: game.installDir?.takeIf { it.isNotBlank() }
    val installDirectory = rawInstallDirectory
        ?: stringResource(R.string.detail2_not_installed)
    val useSmallMonospaceForInstallDirectory =
        rawInstallDirectory?.length?.let { it > 32 } ?: false

    val detailFields = mutableListOf<DetailField>()
    detailFields += DetailField(
        label = stringResource(R.string.detail2_playtime),
        value = formatPlaytime(playtimeHours),
    )
    detailFields += DetailField(
        label = stringResource(R.string.detail2_source),
        value = sourceName,
    )
    detailFields += DetailField(
        label = stringResource(R.string.detail2_platform),
        value = platformName,
    )
    detailFields += DetailField(
        label = stringResource(R.string.detail2_install_directory),
        value = installDirectory,
        selectable = true,
        useSmallMonospace = useSmallMonospaceForInstallDirectory,
    )

    if (loadedDetail != null) {
        loadedDetail.releaseDate?.displayText?.let { releaseDate ->
            detailFields += DetailField(
                label = stringResource(R.string.detail2_release_date),
                value = releaseDate,
            )
        }
        if (loadedDetail.developerNames.isNotEmpty()) {
            detailFields += DetailField(
                label = stringResource(R.string.detail2_developers),
                value = loadedDetail.developerNames.joinToString(", "),
            )
        }
        if (loadedDetail.publisherNames.isNotEmpty()) {
            detailFields += DetailField(
                label = stringResource(R.string.detail2_publishers),
                value = loadedDetail.publisherNames.joinToString(", "),
            )
        }
        loadedDetail.criticScore?.let { score ->
            detailFields += DetailField(
                label = stringResource(R.string.detail2_critic_score),
                value = stringResource(R.string.detail2_score_value, score),
            )
        }
        loadedDetail.communityScore?.let { score ->
            detailFields += DetailField(
                label = stringResource(R.string.detail2_community_score),
                value = stringResource(R.string.detail2_score_value, score),
            )
        }
        loadedDetail.userScore?.let { score ->
            detailFields += DetailField(
                label = stringResource(R.string.detail2_user_score),
                value = stringResource(R.string.detail2_score_value, score),
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = game.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.detail2_cd_back),
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            imageVector = if (isFavorite) {
                                Icons.Default.Favorite
                            } else {
                                Icons.Default.FavoriteBorder
                            },
                            contentDescription = stringResource(
                                R.string.detail2_cd_toggle_favorite,
                            ),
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
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
            ) {
                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    if (coverUrl != null) {
                        AsyncImage(
                            model = coverUrl,
                            contentDescription = stringResource(
                                R.string.detail2_cd_game_cover,
                                game.name,
                            ),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(64.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = game.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Spacer(modifier = Modifier.height(10.dp))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    InfoBadge(
                        text = badgeSourceName,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    InfoBadge(
                        text = badgePlatformName,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                    InfoBadge(
                        text = stringResource(
                            if (isInstalled) {
                                R.string.detail2_installed
                            } else {
                                R.string.detail2_not_installed
                            },
                        ),
                        containerColor = if (isInstalled) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        contentColor = if (isInstalled) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                SectionTitle(text = stringResource(R.string.detail2_remote_actions))
                Spacer(modifier = Modifier.height(8.dp))

                RemoteActionsCard(
                    actionState = actionState,
                    isInstalled = isInstalled,
                    onLaunch = onLaunch,
                    onInstall = onInstall,
                    onDismissAction = onDismissAction,
                )

                Spacer(modifier = Modifier.height(24.dp))

                SectionTitle(text = stringResource(R.string.detail2_details))
                Spacer(modifier = Modifier.height(8.dp))

                DetailsCard(fields = detailFields)

                DetailStateContent(
                    detailState = detailState,
                    onRetryDetail = onRetryDetail,
                )

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = stringResource(R.string.detail2_game_id, game.id),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun RemoteActionsCard(
    actionState: GameActionState,
    isInstalled: Boolean,
    onLaunch: () -> Unit,
    onInstall: () -> Unit,
    onDismissAction: () -> Unit,
) {
    val actionsEnabled = actionState !is GameActionState.InProgress

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    onClick = onLaunch,
                    enabled = actionsEnabled && isInstalled,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.detail2_action_play),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OutlinedButton(
                    onClick = onInstall,
                    enabled = actionsEnabled && !isInstalled,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.detail2_action_install),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (!isInstalled) {
                Text(
                    text = stringResource(R.string.detail2_install_required_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                text = stringResource(R.string.detail2_remote_actions_help),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            ActionStateContent(
                actionState = actionState,
                onDismissAction = onDismissAction,
            )
        }
    }
}

@Composable
private fun ActionStateContent(
    actionState: GameActionState,
    onDismissAction: () -> Unit,
) {
    when (actionState) {
        GameActionState.Idle -> Unit

        is GameActionState.InProgress -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                )
                Text(
                    text = actionState.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        is GameActionState.Success -> {
            MessageBanner(
                message = actionState.message,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                actionLabel = stringResource(R.string.detail2_dismiss),
                onAction = onDismissAction,
            )
        }

        is GameActionState.Error -> {
            MessageBanner(
                message = actionState.message,
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                actionLabel = stringResource(R.string.detail2_dismiss),
                onAction = onDismissAction,
            )
        }
    }
}

@Composable
private fun DetailsCard(fields: List<DetailField>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            fields.forEachIndexed { index, field ->
                InfoRow(
                    label = field.label,
                    value = field.value,
                    selectable = field.selectable,
                    useSmallMonospace = field.useSmallMonospace,
                )
                if (index < fields.lastIndex) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailStateContent(
    detailState: GameDetailUiState,
    onRetryDetail: () -> Unit,
) {
    when (detailState) {
        GameDetailUiState.Idle -> Unit

        GameDetailUiState.Loading -> {
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                )
                Text(
                    text = stringResource(R.string.detail2_loading_details),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        is GameDetailUiState.Error -> {
            Spacer(modifier = Modifier.height(16.dp))
            MessageBanner(
                message = detailState.message,
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                actionLabel = stringResource(R.string.detail2_retry),
                onAction = onRetryDetail,
            )
        }

        is GameDetailUiState.Success -> {
            DetailSections(detail = detailState.detail)
        }
    }
}

@Composable
private fun DetailSections(detail: GameDetail) {
    val description = detail.description
    if (!description.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(20.dp))
        SectionTitle(text = stringResource(R.string.detail2_about))
        Spacer(modifier = Modifier.height(8.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        ) {
            Text(
                text = description,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }

    if (detail.genreNames.isNotEmpty()) {
        Spacer(modifier = Modifier.height(20.dp))
        SectionTitle(text = stringResource(R.string.detail2_genres))
        Spacer(modifier = Modifier.height(8.dp))
        BadgeFlow(
            items = detail.genreNames,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }

    if (detail.tagNames.isNotEmpty()) {
        Spacer(modifier = Modifier.height(20.dp))
        SectionTitle(text = stringResource(R.string.detail2_tags))
        Spacer(modifier = Modifier.height(8.dp))
        BadgeFlow(
            items = detail.tagNames,
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    val links = detail.links.orEmpty().mapNotNull { link ->
        val url = link.url?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        if (url.startsWith("http://") || url.startsWith("https://")) {
            val label = link.name?.takeIf { it.isNotBlank() } ?: url
            label to url
        } else {
            null
        }
    }
    if (links.isNotEmpty()) {
        Spacer(modifier = Modifier.height(20.dp))
        SectionTitle(text = stringResource(R.string.detail2_links))
        Spacer(modifier = Modifier.height(8.dp))
        val uriHandler = LocalUriHandler.current
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            links.forEach { (label, url) ->
                OutlinedButton(
                    onClick = { uriHandler.openUri(url) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = label,
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Start,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BadgeFlow(
    items: List<String>,
    containerColor: Color,
    contentColor: Color,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.forEach { item ->
            InfoBadge(
                text = item,
                containerColor = containerColor,
                contentColor = contentColor,
            )
        }
    }
}

@Composable
private fun InfoBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
private fun MessageBanner(
    message: String,
    containerColor: Color,
    contentColor: Color,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = message,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(
                onClick = onAction,
                colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
            ) {
                Text(text = actionLabel)
            }
        }
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
    selectable: Boolean = false,
    useSmallMonospace: Boolean = false,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(4.dp))
        val valueStyle = if (useSmallMonospace) {
            MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
        } else {
            MaterialTheme.typography.bodyMedium
        }
        if (selectable) {
            SelectionContainer {
                Text(
                    text = value,
                    style = valueStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        } else {
            Text(
                text = value,
                style = valueStyle,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

private data class DetailField(
    val label: String,
    val value: String,
    val selectable: Boolean = false,
    val useSmallMonospace: Boolean = false,
)

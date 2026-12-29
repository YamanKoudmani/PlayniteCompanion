package dev.knour.playnitecompanion.ui.setup

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.knour.playnitecompanion.R
import dev.knour.playnitecompanion.data.ServerUrl
import dev.knour.playnitecompanion.data.model.DiscoveredServer
import dev.knour.playnitecompanion.ui.SetupUiState
import dev.knour.playnitecompanion.ui.components.BrandActionButton
import dev.knour.playnitecompanion.ui.components.BrandLogo
import kotlinx.coroutines.launch

private const val PAGE_COUNT = 4
private const val PLAYNITE_DOWNLOAD_URL = "https://playnite.link/"
private const val BRIDGE_GITHUB_URL = "https://github.com/YamanKoudmani/PlayniteCompanion"
private const val PAGE_PC = 1
private const val PAGE_FIND = 2
private const val PAGE_PAIR = 3

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupScreen(
    state: SetupUiState,
    canGoBack: Boolean,
    onBack: () -> Unit,
    onServerUrlChange: (String) -> Unit,
    onPairingCodeChange: (String) -> Unit,
    onDiscover: () -> Unit,
    onSelectServer: (DiscoveredServer) -> Unit,
    onPair: () -> Unit,
) {
    val pagerState = rememberPagerState(pageCount = { PAGE_COUNT })
    val coroutineScope = rememberCoroutineScope()
    var showManual by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(pagerState.currentPage) {
        if (pagerState.currentPage == PAGE_FIND && !state.discoveredOnce && !state.isDiscovering) {
            onDiscover()
        }
    }
    LaunchedEffect(state.discoveredOnce, state.isDiscovering, state.discoveredServers.size) {
        if (state.discoveredOnce && !state.isDiscovering && state.discoveredServers.isEmpty()) {
            showManual = true
        }
    }

    val normalizedUrl = ServerUrl.normalize(state.serverUrl)
    val canContinueFromFind = normalizedUrl != null
    val canPair = normalizedUrl != null && state.pairingCode.isNotBlank() && !state.isPairing

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.auth_setup_title)) },
                navigationIcon = {
                    if (canGoBack) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.auth_setup_back),
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) { page ->
                when (page) {
                    0 -> WelcomePage()
                    PAGE_PC -> PreparePcPage()
                    PAGE_FIND -> FindPcPage(
                        state = state,
                        showManual = showManual,
                        onToggleManual = { showManual = !showManual },
                        onDiscover = onDiscover,
                        onServerUrlChange = onServerUrlChange,
                        onSelectServer = { server ->
                            onSelectServer(server)
                            coroutineScope.launch { pagerState.animateScrollToPage(PAGE_PAIR) }
                        },
                    )
                    else -> PairPage(
                        state = state,
                        onPairingCodeChange = onPairingCodeChange,
                    )
                }
            }
            BottomControls(
                currentPage = pagerState.currentPage,
                canContinueFromFind = canContinueFromFind,
                canPair = canPair,
                isPairing = state.isPairing,
                onBack = {
                    coroutineScope.launch {
                        pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                    }
                },
                onNext = {
                    coroutineScope.launch {
                        pagerState.animateScrollToPage((pagerState.currentPage + 1).coerceAtMost(PAGE_COUNT - 1))
                    }
                },
                onPair = onPair,
            )
        }
    }
}

@Composable
private fun WelcomePage() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BrandLogo(
                modifier = Modifier.size(148.dp),
                contentDescription = stringResource(R.string.auth_setup_logo_cd),
            )
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.auth_setup_welcome_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.auth_setup_welcome_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.auth_setup_swipe_hint),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun PreparePcPage() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
    ) {
        StepHeader(
            icon = Icons.Default.Settings,
            title = stringResource(R.string.auth_setup_pc_title),
            subtitle = stringResource(R.string.auth_setup_pc_subtitle),
        )
        val uriHandler = LocalUriHandler.current
        Spacer(modifier = Modifier.height(24.dp))
        NumberedStepCard(
            number = 1,
            text = stringResource(R.string.auth_setup_pc_check_1),
            action = {
                BridgeLinkButton(
                    text = stringResource(R.string.auth_setup_get_playnite),
                    onClick = { uriHandler.openUri(PLAYNITE_DOWNLOAD_URL) },
                )
            },
        )
        Spacer(modifier = Modifier.height(12.dp))
        NumberedStepCard(
            number = 2,
            text = stringResource(R.string.auth_setup_pc_check_2),
            subtitle = stringResource(R.string.auth_setup_pc_check_2_hint),
            highlighted = true,
            action = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BridgeLinkButton(
                        text = stringResource(R.string.auth_setup_get_bridge),
                        onClick = { uriHandler.openUri(BRIDGE_GITHUB_URL) },
                    )
                    SelectionContainer {
                        Text(
                            text = stringResource(R.string.auth_setup_bridge_repo),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        )
                    }
                }
            },
        )
        Spacer(modifier = Modifier.height(12.dp))
        NumberedStepCard(
            number = 3,
            text = stringResource(R.string.auth_setup_pc_check_3),
        )
        Spacer(modifier = Modifier.height(22.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = stringResource(R.string.auth_setup_pc_installer_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    text = stringResource(R.string.auth_setup_pc_installer_body),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        Spacer(modifier = Modifier.height(18.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Image(
                    painter = painterResource(R.drawable.onboarding_phone_button),
                    contentDescription = stringResource(R.string.auth_setup_phone_button_image_cd),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.FillWidth,
                )
                Text(
                    text = stringResource(R.string.auth_setup_phone_button_caption),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun FindPcPage(
    state: SetupUiState,
    showManual: Boolean,
    onToggleManual: () -> Unit,
    onDiscover: () -> Unit,
    onServerUrlChange: (String) -> Unit,
    onSelectServer: (DiscoveredServer) -> Unit,
) {
    val invalidAddress = state.serverUrl.isNotBlank() && ServerUrl.normalize(state.serverUrl) == null
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
    ) {
        StepHeader(
            icon = Icons.Default.Search,
            title = stringResource(R.string.auth_setup_find_title),
            subtitle = stringResource(R.string.auth_setup_find_subtitle),
        )
        Spacer(modifier = Modifier.height(20.dp))
        OutlinedButton(
            onClick = onDiscover,
            enabled = !state.isDiscovering,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            if (state.isDiscovering) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(stringResource(R.string.auth_setup_scanning))
            } else {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(stringResource(R.string.auth_setup_scan))
            }
        }

        if (state.discoveredServers.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            state.discoveredServers.forEach { server ->
                val selected = ServerUrl.normalize(state.serverUrl) == server.baseUrl
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .clickable { onSelectServer(server) },
                    colors = CardDefaults.cardColors(
                        containerColor = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = if (selected) Icons.Default.CheckCircle else Icons.Default.Settings,
                            contentDescription = null,
                            tint = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = server.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                            Text(
                                text = server.baseUrl,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }
        } else if (state.discoveredOnce && !state.isDiscovering) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.auth_setup_not_found),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        if (!showManual) {
            TextButton(onClick = onToggleManual) {
                Text(stringResource(R.string.auth_setup_enter_manually))
            }
        } else {
            OutlinedTextField(
                value = state.serverUrl,
                onValueChange = onServerUrlChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                label = { Text(stringResource(R.string.auth_setup_server_address)) },
                placeholder = { Text(stringResource(R.string.auth_setup_server_placeholder)) },
                isError = invalidAddress,
                supportingText = if (invalidAddress) {
                    {
                        Text(stringResource(R.string.auth_setup_server_error))
                    }
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
            TextButton(onClick = onToggleManual) {
                Text(stringResource(R.string.auth_setup_hide_manual))
            }
        }
    }
}

@Composable
private fun PairPage(
    state: SetupUiState,
    onPairingCodeChange: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(36.dp),
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.auth_setup_pair_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.auth_setup_pair_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(24.dp))
        OutlinedTextField(
            value = state.pairingCode,
            onValueChange = onPairingCodeChange,
            modifier = Modifier.fillMaxWidth(0.8f),
            singleLine = true,
            textStyle = MaterialTheme.typography.headlineMedium.copy(
                textAlign = TextAlign.Center,
                letterSpacing = 8.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            label = {
                Text(
                    text = stringResource(R.string.auth_setup_pairing_code),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
            },
            placeholder = {
                Text(
                    text = stringResource(R.string.auth_setup_pairing_code_placeholder),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            shape = RoundedCornerShape(16.dp),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.auth_setup_pair_note),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (state.errorMessage != null) {
            Spacer(modifier = Modifier.height(16.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = state.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun StepHeader(
    icon: ImageVector,
    title: String,
    subtitle: String,
) {
    Box(
        modifier = Modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(32.dp),
        )
    }
    Spacer(modifier = Modifier.height(16.dp))
    Text(
        text = title,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.SemiBold,
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun NumberedStepCard(
    number: Int,
    text: String,
    subtitle: String? = null,
    highlighted: Boolean = false,
    action: (@Composable () -> Unit)? = null,
) {
    val shape = RoundedCornerShape(18.dp)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = if (highlighted) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        contentColor = if (highlighted) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        tonalElevation = if (highlighted) 0.dp else 1.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(
                        if (highlighted) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        }
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = number.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (highlighted) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (highlighted) {
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
                if (action != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    action()
                }
            }
        }
    }
}

@Composable
private fun BridgeLinkButton(
    text: String,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun BottomControls(
    currentPage: Int,
    canContinueFromFind: Boolean,
    canPair: Boolean,
    isPairing: Boolean,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onPair: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.auth_setup_step_progress, currentPage + 1, PAGE_COUNT),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(PAGE_COUNT) { index ->
                    val selected = index == currentPage
                    Box(
                        modifier = Modifier
                            .size(if (selected) 10.dp else 8.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (currentPage > 0) {
                    TextButton(
                        onClick = onBack,
                        modifier = Modifier.height(68.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.auth_setup_back),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
                val actionModifier = Modifier.weight(1f)
                when (currentPage) {
                    0 -> BrandActionButton(
                        text = stringResource(R.string.auth_setup_get_started),
                        onClick = onNext,
                        modifier = actionModifier,
                    )
                    PAGE_PC -> BrandActionButton(
                        text = stringResource(R.string.auth_setup_next_find),
                        onClick = onNext,
                        modifier = actionModifier,
                    )
                    PAGE_FIND -> BrandActionButton(
                        text = stringResource(R.string.auth_setup_next),
                        onClick = onNext,
                        modifier = actionModifier,
                        enabled = canContinueFromFind,
                    )
                    PAGE_PAIR -> BrandActionButton(
                        text = if (isPairing) {
                            stringResource(R.string.auth_setup_pairing)
                        } else {
                            stringResource(R.string.auth_setup_pair)
                        },
                        onClick = onPair,
                        modifier = actionModifier,
                        enabled = canPair,
                        loading = isPairing,
                    )
                    else -> BrandActionButton(
                        text = stringResource(R.string.auth_setup_next),
                        onClick = onNext,
                        modifier = actionModifier,
                    )
                }
            }
        }
    }
}
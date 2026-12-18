package com.example.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.ui.components.MatematikakWebView
import com.example.ui.components.SyncStatusSheet
import com.example.ui.theme.SyncEmerald
import com.example.ui.theme.SyncEmeraldContainer
import com.example.ui.theme.SyncOfflineContainer
import com.example.ui.theme.SyncOfflineRed

@Composable
fun MatematikakScreen(viewModel: MatematikakViewModel = viewModel()) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current

  BackHandler(enabled = uiState.canGoBack) { viewModel.goBack() }

  val openExternalBrowser = {
    try {
      val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uiState.currentUrl))
      context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
      // No browser available
    }
  }

  val shareCurrentLink = {
    val sendIntent =
      Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, uiState.pageTitle)
        putExtra(Intent.EXTRA_TEXT, uiState.currentUrl)
      }
    try {
      context.startActivity(
        Intent.createChooser(sendIntent, context.getString(R.string.share_chooser_title))
      )
    } catch (_: ActivityNotFoundException) {
      // No app can handle the share intent
    }
  }

  val infiniteTransition = rememberInfiniteTransition(label = "refresh_spin")
  val spinAngle by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 900, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "spin_angle",
    )
  val refreshRotation = if (uiState.isLoading || uiState.isForceRefreshing) spinAngle else 0f

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val isExpandedWidth = maxWidth >= 600.dp

    if (isExpandedWidth) {
      Row(
        modifier =
          Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
      ) {
        NavigationRail(
          containerColor = MaterialTheme.colorScheme.surface,
          header = {
            FloatingActionButton(
              onClick = { viewModel.forceRefresh() },
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.padding(top = 8.dp).testTag("nav_refresh_button"),
            ) {
              Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = stringResource(R.string.action_refresh),
                modifier = Modifier.rotate(refreshRotation),
              )
            }
          },
        ) {
          Spacer(modifier = Modifier.height(16.dp))
          NavigationRailItem(
            selected = false,
            onClick = { viewModel.goBack() },
            enabled = uiState.canGoBack,
            icon = {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
              )
            },
            label = { Text(stringResource(R.string.action_back)) },
            modifier = Modifier.testTag("nav_back_button"),
          )
          NavigationRailItem(
            selected = false,
            onClick = { viewModel.goForward() },
            enabled = uiState.canGoForward,
            icon = {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = stringResource(R.string.action_forward),
              )
            },
            label = { Text(stringResource(R.string.action_forward)) },
            modifier = Modifier.testTag("nav_forward_button"),
          )
          NavigationRailItem(
            selected = true,
            onClick = { viewModel.navigateHome() },
            icon = {
              Icon(
                imageVector = Icons.Filled.Home,
                contentDescription = stringResource(R.string.action_home),
              )
            },
            label = { Text(stringResource(R.string.action_home)) },
            modifier = Modifier.testTag("nav_home_button"),
          )
          NavigationRailItem(
            selected = uiState.showSyncSheet,
            onClick = { viewModel.setShowSyncSheet(true) },
            icon = {
              Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = stringResource(R.string.action_sync_info),
              )
            },
            label = { Text(stringResource(R.string.action_sync_info)) },
            modifier = Modifier.testTag("nav_status_button"),
          )
        }

        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
          MatematikakTopHeader(
            uiState = uiState,
            refreshRotation = refreshRotation,
            onForceRefresh = { viewModel.forceRefresh() },
            onOpenSyncSheet = { viewModel.setShowSyncSheet(true) },
          )
          MatematikakContentArea(
            uiState = uiState,
            viewModel = viewModel,
            modifier = Modifier.weight(1f).fillMaxWidth(),
          )
        }
      }
    } else {
      Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
          MatematikakTopHeader(
            uiState = uiState,
            refreshRotation = refreshRotation,
            onForceRefresh = { viewModel.forceRefresh() },
            onOpenSyncSheet = { viewModel.setShowSyncSheet(true) },
            applyStatusBarPadding = true,
          )
        },
        bottomBar = {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            windowInsets = WindowInsets.navigationBars,
          ) {
            NavigationBarItem(
              selected = false,
              onClick = { viewModel.goBack() },
              enabled = uiState.canGoBack,
              icon = {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                  contentDescription = stringResource(R.string.action_back),
                )
              },
              label = { Text(stringResource(R.string.action_back)) },
              modifier = Modifier.testTag("nav_back_button"),
            )
            NavigationBarItem(
              selected = false,
              onClick = { viewModel.goForward() },
              enabled = uiState.canGoForward,
              icon = {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                  contentDescription = stringResource(R.string.action_forward),
                )
              },
              label = { Text(stringResource(R.string.action_forward)) },
              modifier = Modifier.testTag("nav_forward_button"),
            )
            NavigationBarItem(
              selected = false,
              onClick = { viewModel.navigateHome() },
              icon = {
                Icon(
                  imageVector = Icons.Outlined.Home,
                  contentDescription = stringResource(R.string.action_home),
                )
              },
              label = { Text(stringResource(R.string.action_home)) },
              modifier = Modifier.testTag("nav_home_button"),
            )
            NavigationBarItem(
              selected = true,
              onClick = { viewModel.forceRefresh() },
              icon = {
                Icon(
                  imageVector = Icons.Default.Refresh,
                  contentDescription = stringResource(R.string.action_refresh),
                  modifier = Modifier.rotate(refreshRotation),
                )
              },
              label = { Text(stringResource(R.string.action_refresh)) },
              modifier = Modifier.testTag("nav_refresh_button"),
            )
            NavigationBarItem(
              selected = uiState.showSyncSheet,
              onClick = { viewModel.setShowSyncSheet(true) },
              icon = {
                Icon(
                  imageVector = Icons.Filled.Info,
                  contentDescription = stringResource(R.string.action_sync_info),
                )
              },
              label = { Text(stringResource(R.string.action_sync_info)) },
              modifier = Modifier.testTag("nav_status_button"),
            )
          }
        },
      ) { innerPadding ->
        MatematikakContentArea(
          uiState = uiState,
          viewModel = viewModel,
          modifier = Modifier.fillMaxSize().padding(innerPadding),
        )
      }
    }
  }

  if (uiState.showSyncSheet) {
    SyncStatusSheet(
      uiState = uiState,
      onDismiss = { viewModel.setShowSyncSheet(false) },
      onForceRefresh = { viewModel.forceRefresh() },
      onToggleAutoRefresh = { viewModel.setAutoRefreshOnLaunch(it) },
      onOpenExternalBrowser = openExternalBrowser,
      onShareLink = shareCurrentLink,
    )
  }
}

@Composable
private fun MatematikakTopHeader(
  uiState: MatematikakUiState,
  refreshRotation: Float,
  onForceRefresh: () -> Unit,
  onOpenSyncSheet: () -> Unit,
  applyStatusBarPadding: Boolean = false,
) {
  Surface(
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 2.dp,
    shadowElevation = 2.dp,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth().let { mod ->
          if (applyStatusBarPadding) mod.statusBarsPadding() else mod
        }
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.size(40.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text(
              text = "Σ",
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = uiState.pageTitle,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          SyncStatusBadge(uiState = uiState, onClick = onOpenSyncSheet)
        }

        Button(
          onClick = onForceRefresh,
          shape = RoundedCornerShape(24.dp),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
          modifier = Modifier.minimumInteractiveComponentSize().testTag("refresh_top_button"),
        ) {
          Icon(
            imageVector = Icons.Default.Refresh,
            contentDescription = stringResource(R.string.action_refresh),
            modifier = Modifier.size(18.dp).rotate(refreshRotation),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.action_refresh),
            style = MaterialTheme.typography.labelLarge,
          )
        }

        IconButton(
          onClick = onOpenSyncSheet,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("sync_info_button"),
        ) {
          Icon(
            imageVector = Icons.Default.Sync,
            contentDescription = stringResource(R.string.action_sync_info),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      if (uiState.isLoading || uiState.isForceRefreshing) {
        if (uiState.loadProgress in 1..99) {
          LinearProgressIndicator(
            progress = { uiState.loadProgress / 100f },
            modifier = Modifier.fillMaxWidth().height(3.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
          )
        } else {
          LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth().height(3.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
private fun SyncStatusBadge(uiState: MatematikakUiState, onClick: () -> Unit) {
  val (bgColor, contentColor, label, icon) =
    when (uiState.syncVisualState) {
      SyncVisualState.OFFLINE ->
        Quad(
          SyncOfflineContainer,
          SyncOfflineRed,
          stringResource(R.string.status_offline),
          Icons.Default.CloudOff,
        )
      SyncVisualState.WAKING_SERVER ->
        Quad(
          MaterialTheme.colorScheme.tertiaryContainer,
          MaterialTheme.colorScheme.onTertiaryContainer,
          stringResource(R.string.status_waking_server),
          Icons.Default.Sync,
        )
      SyncVisualState.SYNCING ->
        Quad(
          MaterialTheme.colorScheme.secondaryContainer,
          MaterialTheme.colorScheme.onSecondaryContainer,
          stringResource(R.string.status_syncing),
          Icons.Default.Sync,
        )
      SyncVisualState.ERROR ->
        Quad(
          SyncOfflineContainer,
          SyncOfflineRed,
          uiState.errorDescription ?: stringResource(R.string.error_server_title),
          Icons.Default.CloudOff,
        )
      SyncVisualState.SYNCED,
      SyncVisualState.IDLE -> {
        val syncedText =
          uiState.formattedLastSynced?.let { stringResource(R.string.status_synced, it) }
            ?: stringResource(R.string.status_never_synced)
        Quad(SyncEmeraldContainer, SyncEmerald, syncedText, Icons.Default.CloudDone)
      }
    }

  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(8.dp),
    color = bgColor,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(contentColor))
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = contentColor,
        modifier = Modifier.size(12.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = contentColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun MatematikakContentArea(
  uiState: MatematikakUiState,
  viewModel: MatematikakViewModel,
  modifier: Modifier = Modifier,
) {
  Box(modifier = modifier) {
    MatematikakWebView(
      pendingAction = uiState.pendingWebAction,
      onActionHandled = viewModel::markWebActionHandled,
      onPageStarted = viewModel::onPageStarted,
      onProgressChanged = viewModel::onProgressChanged,
      onPageFinished = viewModel::onPageFinished,
      onPageError = viewModel::onPageError,
      modifier = Modifier.fillMaxSize(),
    )

    AnimatedVisibility(
      visible = (!uiState.hasCompletedInitialLoad || uiState.isWakingServer) && !uiState.hasLoadError,
      enter = fadeIn(tween(150)),
      exit = fadeOut(tween(220)),
      modifier = Modifier.fillMaxSize(),
    ) {
      Surface(
        color =
          if (!uiState.hasCompletedInitialLoad) MaterialTheme.colorScheme.background
          else MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
        modifier = Modifier.fillMaxSize(),
      ) {
        Box(
          modifier = Modifier.fillMaxSize().padding(24.dp),
          contentAlignment = Alignment.Center,
        ) {
          Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              Image(
                painter = painterResource(id = R.drawable.img_sync_math_1796660292047),
                contentDescription = stringResource(R.string.sync_illustration_desc),
                contentScale = ContentScale.Crop,
                modifier =
                  Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(16.dp)),
              )

              CircularProgressIndicator(
                modifier = Modifier.size(32.dp),
                strokeWidth = 3.dp,
                color = MaterialTheme.colorScheme.primary,
              )

              Text(
                text =
                  if (uiState.isWakingServer) stringResource(R.string.status_waking_server)
                  else stringResource(R.string.loading_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
              )

              Text(
                text =
                  if (uiState.isWakingServer) stringResource(R.string.loading_waking_subtitle)
                  else stringResource(R.string.loading_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
            }
          }
        }
      }
    }

    AnimatedVisibility(
      visible = uiState.hasLoadError,
      enter = fadeIn(tween(220)),
      exit = fadeOut(tween(180)),
      modifier = Modifier.fillMaxSize(),
    ) {
      ConnectionFallbackOverlay(
        isOnline = uiState.isOnline,
        errorDetail = uiState.errorDescription,
        onRetry = { viewModel.forceRefresh() },
      )
    }
  }
}

@Composable
private fun ConnectionFallbackOverlay(
  isOnline: Boolean,
  errorDetail: String?,
  onRetry: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.background,
    modifier = Modifier.fillMaxSize(),
  ) {
    Box(
      modifier = Modifier.fillMaxSize().padding(24.dp),
      contentAlignment = Alignment.Center,
    ) {
      Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Image(
            painter = painterResource(id = R.drawable.img_sync_math_1796660292047),
            contentDescription = stringResource(R.string.sync_illustration_desc),
            contentScale = ContentScale.Crop,
            modifier =
              Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(16.dp)),
          )

          Text(
            text =
              if (!isOnline) stringResource(R.string.error_offline_title)
              else stringResource(R.string.error_server_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
          )

          Text(
            text =
              if (!isOnline) stringResource(R.string.error_offline_body)
              else stringResource(R.string.error_server_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )

          if (!errorDetail.isNullOrBlank()) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
              Text(
                text = errorDetail,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              )
            }
          }

          Button(
            onClick = onRetry,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("retry_refresh_button"),
          ) {
            Icon(
              imageVector = Icons.Default.Refresh,
              contentDescription = null,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.action_retry),
              style = MaterialTheme.typography.labelLarge,
            )
          }
        }
      }
    }
  }
}

private data class Quad<A, B, C, D>(
  val first: A,
  val second: B,
  val third: C,
  val fourth: D,
)

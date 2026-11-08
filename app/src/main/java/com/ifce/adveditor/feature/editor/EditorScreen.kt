package com.ifce.adveditor.feature.editor

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.ifce.adveditor.R
import com.ifce.adveditor.data.model.AudioDescription
import com.ifce.adveditor.data.model.VideoProject
import com.ifce.adveditor.ui.theme.ADVEditorTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.isActive
import java.util.Locale

@Composable
fun EditorRoute(viewModel: EditorViewModel = viewModel()) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val videoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let(viewModel::importVideo) },
    )
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                videoLauncher.launch(arrayOf("video/*"))
            } else {
                viewModel.storagePermissionDenied()
            }
        },
    )

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    EditorScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onAddVideo = {
            val needsPermission = Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE,
                ) != PackageManager.PERMISSION_GRANTED

            if (needsPermission) {
                permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            } else {
                videoLauncher.launch(arrayOf("video/*"))
            }
        },
        onPlaybackPositionChanged = viewModel::updatePlaybackPosition,
        onVideoDurationChanged = viewModel::updateVideoDuration,
        onDescriptionTextChanged = viewModel::updateDescriptionText,
        onDescriptionTimeChanged = viewModel::updateDescriptionTime,
        onSaveDescription = viewModel::saveDescription,
        onEditDescription = viewModel::editDescription,
        onCancelDescriptionEditing = viewModel::cancelDescriptionEditing,
        onDeleteDescription = viewModel::deleteDescription,
    )
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorScreen(
    uiState: EditorUiState,
    snackbarHostState: SnackbarHostState,
    onAddVideo: () -> Unit,
    onPlaybackPositionChanged: (Uri, Long) -> Unit,
    onVideoDurationChanged: (Uri, Long) -> Unit,
    onDescriptionTextChanged: (String) -> Unit,
    onDescriptionTimeChanged: (String) -> Unit,
    onSaveDescription: () -> Unit,
    onEditDescription: (Long) -> Unit,
    onCancelDescriptionEditing: () -> Unit,
    onDeleteDescription: () -> Unit,
) {
    val addVideoDescription = stringResource(R.string.add_video)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(
                        onClick = onAddVideo,
                        enabled = !uiState.isImporting,
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .semantics { contentDescription = addVideoDescription },
                    ) {
                        Text(
                            text = "+",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .padding(innerPadding)
                    .fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        } else {
            EditorContent(
                uiState = uiState,
                onPlaybackPositionChanged = onPlaybackPositionChanged,
                onVideoDurationChanged = onVideoDurationChanged,
                onDescriptionTextChanged = onDescriptionTextChanged,
                onDescriptionTimeChanged = onDescriptionTimeChanged,
                onSaveDescription = onSaveDescription,
                onEditDescription = onEditDescription,
                onCancelDescriptionEditing = onCancelDescriptionEditing,
                onDeleteDescription = onDeleteDescription,
                modifier = Modifier.padding(innerPadding),
            )
        }
    }
}

@Composable
private fun EditorContent(
    uiState: EditorUiState,
    onPlaybackPositionChanged: (Uri, Long) -> Unit,
    onVideoDurationChanged: (Uri, Long) -> Unit,
    onDescriptionTextChanged: (String) -> Unit,
    onDescriptionTimeChanged: (String) -> Unit,
    onSaveDescription: () -> Unit,
    onEditDescription: (Long) -> Unit,
    onCancelDescriptionEditing: () -> Unit,
    onDeleteDescription: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val video = uiState.video
        if (video == null || uiState.isImporting) {
            EmptyVideoArea(uiState.isImporting)
        } else {
            Text(
                text = video.name,
                style = MaterialTheme.typography.titleMedium,
            )
            VideoPlayer(
                video = video,
                initialPositionMs = uiState.playbackPositionMs,
                seekRequest = uiState.seekRequest,
                onPlaybackPositionChanged = onPlaybackPositionChanged,
                onVideoDurationChanged = onVideoDurationChanged,
            )
        }

        DescriptionEditor(
            uiState = uiState,
            enabled = video != null && !uiState.isImporting,
            onDescriptionTextChanged = onDescriptionTextChanged,
            onDescriptionTimeChanged = onDescriptionTimeChanged,
            onSaveDescription = onSaveDescription,
            onEditDescription = onEditDescription,
            onCancelDescriptionEditing = onCancelDescriptionEditing,
            onDeleteDescription = onDeleteDescription,
        )
    }
}

@Composable
private fun DescriptionEditor(
    uiState: EditorUiState,
    enabled: Boolean,
    onDescriptionTextChanged: (String) -> Unit,
    onDescriptionTimeChanged: (String) -> Unit,
    onSaveDescription: () -> Unit,
    onEditDescription: (Long) -> Unit,
    onCancelDescriptionEditing: () -> Unit,
    onDeleteDescription: () -> Unit,
) {
    val isEditing = uiState.editingDescriptionId != null
    val timeText = if (uiState.descriptionFollowsPlayback) {
        formatAdvTime(uiState.playbackPositionMs)
    } else {
        uiState.descriptionTimeText
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(
                    if (isEditing) R.string.edit_description else R.string.new_description,
                ),
                style = MaterialTheme.typography.headlineSmall,
            )
            OutlinedTextField(
                value = uiState.descriptionText,
                onValueChange = onDescriptionTextChanged,
                enabled = enabled,
                label = { Text(stringResource(R.string.description_text)) },
                placeholder = { Text(stringResource(R.string.description_placeholder)) },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = timeText,
                onValueChange = onDescriptionTimeChanged,
                enabled = enabled,
                singleLine = true,
                label = { Text(stringResource(R.string.description_time)) },
                supportingText = { Text(stringResource(R.string.description_time_format)) },
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = onSaveDescription,
                enabled = enabled && uiState.descriptionText.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    stringResource(
                        if (isEditing) R.string.save_changes else R.string.add_description,
                    ),
                )
            }
            if (isEditing) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(
                        onClick = onCancelDescriptionEditing,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.cancel_editing))
                    }
                    TextButton(
                        onClick = onDeleteDescription,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = stringResource(R.string.delete_description),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            Text(
                text = stringResource(R.string.description_list, uiState.descriptions.size),
                style = MaterialTheme.typography.titleMedium,
            )
            if (uiState.hasUnsavedChanges) {
                Text(
                    text = stringResource(R.string.unsaved_descriptions),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            if (uiState.descriptions.isEmpty()) {
                Text(
                    text = stringResource(R.string.no_audio_descriptions),
                    style = MaterialTheme.typography.bodyLarge,
                )
            } else {
                uiState.descriptions.forEachIndexed { index, description ->
                    DescriptionItem(
                        number = index + 1,
                        description = description,
                        selected = description.id == uiState.editingDescriptionId,
                        onClick = { onEditDescription(description.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DescriptionItem(
    number: Int,
    description: AudioDescription,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        shape = MaterialTheme.shapes.small,
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 48.dp),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "$number · ${formatAdvTime(description.timeMs)}",
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                text = description.text,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

@Composable
private fun EmptyVideoArea(isImporting: Boolean) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.medium,
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (isImporting) {
                CircularProgressIndicator()
            } else {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.no_video_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.no_video_description),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoPlayer(
    video: VideoProject,
    initialPositionMs: Long,
    seekRequest: PlayerSeekRequest?,
    onPlaybackPositionChanged: (Uri, Long) -> Unit,
    onVideoDurationChanged: (Uri, Long) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val player = remember(video.videoUri) {
        ExoPlayer.Builder(context)
            .setSeekBackIncrementMs(SEEK_INCREMENT_MS)
            .setSeekForwardIncrementMs(SEEK_INCREMENT_MS)
            .build()
    }

    LaunchedEffect(player) {
        player.setMediaItem(MediaItem.fromUri(video.videoUri))
        player.prepare()
        if (initialPositionMs > 0L) {
            player.seekTo(initialPositionMs)
        }
        while (isActive) {
            onPlaybackPositionChanged(video.videoUri, player.currentPosition)
            if (player.duration > 0L) {
                onVideoDurationChanged(video.videoUri, player.duration)
            }
            delay(PLAYBACK_POSITION_UPDATE_MS)
        }
    }

    LaunchedEffect(player, seekRequest?.id) {
        seekRequest?.let { player.seekTo(it.positionMs) }
    }

    DisposableEffect(player) {
        onDispose {
            onPlaybackPositionChanged(video.videoUri, player.currentPosition)
            player.release()
        }
    }

    DisposableEffect(lifecycleOwner, player) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                player.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    AndroidView(
        factory = { viewContext ->
            PlayerView(viewContext).apply {
                this.player = player
                useController = true
            }
        },
        update = { playerView -> playerView.player = player },
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f),
    )
}

@Preview(showBackground = true)
@Composable
private fun EmptyEditorPreview() {
    ADVEditorTheme(dynamicColor = false) {
        EditorScreen(
            uiState = EditorUiState(),
            snackbarHostState = remember { SnackbarHostState() },
            onAddVideo = {},
            onPlaybackPositionChanged = { _, _ -> },
            onVideoDurationChanged = { _, _ -> },
            onDescriptionTextChanged = {},
            onDescriptionTimeChanged = {},
            onSaveDescription = {},
            onEditDescription = {},
            onCancelDescriptionEditing = {},
            onDeleteDescription = {},
        )
    }
}

private const val SEEK_INCREMENT_MS = 10_000L
private const val PLAYBACK_POSITION_UPDATE_MS = 250L

private fun formatAdvTime(timeMs: Long): String {
    val safeTime = timeMs.coerceAtLeast(0L)
    val hours = safeTime / 3_600_000
    val minutes = safeTime / 60_000 % 60
    val seconds = safeTime / 1_000 % 60
    val milliseconds = safeTime % 1_000
    return String.format(
        Locale.ROOT,
        "%02d:%02d:%02d,%03d",
        hours,
        minutes,
        seconds,
        milliseconds,
    )
}

package com.ifce.adveditor.feature.editor

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.ifce.adveditor.data.repository.AdvRepository
import com.ifce.adveditor.data.parser.AdvTime
import com.ifce.adveditor.feature.projects.ProjectLibraryScreen
import com.ifce.adveditor.feature.projects.ProjectListItem
import com.ifce.adveditor.ui.theme.ADVEditorTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.isActive

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorRoute(viewModel: EditorViewModel = viewModel()) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var chooseVideoAfterAuthorization by remember { mutableStateOf(false) }
    var projectAfterAuthorization by remember { mutableStateOf<VideoProject?>(null) }
    val folderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
        onResult = { uri ->
            if (uri == null) {
                chooseVideoAfterAuthorization = false
                projectAfterAuthorization = null
            } else {
                viewModel.authorizeFolder(uri)
            }
        },
    )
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

    BackHandler(enabled = uiState.destination == EditorDestination.EDITOR) {
        if (!uiState.isBusy) viewModel.requestProjectLibrary()
    }
    uiState.pendingAction?.let { action ->
        val message = when (action) {
            PendingEditorAction.ReturnToProjects,
            is PendingEditorAction.ChangeVideo -> R.string.discard_project_message
            else -> R.string.discard_draft_message
        }
        AlertDialog(
            onDismissRequest = viewModel::dismissDiscard,
            title = { Text(stringResource(R.string.discard_title)) },
            text = { Text(stringResource(message)) },
            confirmButton = {
                TextButton(onClick = viewModel::confirmDiscard) {
                    Text(stringResource(R.string.discard_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissDiscard) {
                    Text(stringResource(R.string.keep_editing))
                }
            },
        )
    }

    fun chooseVideo() {
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            videoLauncher.launch(arrayOf("video/*"))
        }
    }

    LaunchedEffect(
        chooseVideoAfterAuthorization,
        projectAfterAuthorization,
        uiState.needsFolderAccess,
        uiState.isBusy,
    ) {
        if (!uiState.needsFolderAccess && !uiState.isBusy) {
            projectAfterAuthorization?.let { project ->
                projectAfterAuthorization = null
                viewModel.openProject(project)
                return@LaunchedEffect
            }
            if (chooseVideoAfterAuthorization) {
                chooseVideoAfterAuthorization = false
                chooseVideo()
            }
        }
    }

    fun startVideoSelection() {
        if (uiState.needsFolderAccess) {
            chooseVideoAfterAuthorization = true
            folderLauncher.launch(AdvRepository.initialDirectory)
        } else {
            chooseVideo()
        }
    }

    fun openProject(item: ProjectListItem) {
        if (uiState.needsFolderAccess) {
            projectAfterAuthorization = item.project
            folderLauncher.launch(AdvRepository.initialDirectory)
        } else {
            viewModel.openProject(item.project)
        }
    }

    val backToProjectsDescription = stringResource(R.string.back_to_projects)
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            stringResource(
                                if (uiState.destination == EditorDestination.PROJECTS) {
                                    R.string.app_name
                                } else {
                                    R.string.edit_project_title
                                },
                            ),
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                        actionIconContentColor = MaterialTheme.colorScheme.primary,
                    ),
                    navigationIcon = {
                        if (uiState.destination == EditorDestination.EDITOR) {
                            IconButton(
                                onClick = viewModel::requestProjectLibrary,
                                enabled = !uiState.isBusy,
                                modifier = Modifier
                                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                    .semantics {
                                        contentDescription = backToProjectsDescription
                                    },
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = null,
                                )
                            }
                        }
                    },
                )
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
            }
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
        } else if (uiState.destination == EditorDestination.PROJECTS) {
            ProjectLibraryScreen(
                projects = uiState.projects,
                needsFolderAccess = uiState.needsFolderAccess,
                isImporting = uiState.isImporting,
                hasLoadError = uiState.hasProjectLoadError,
                onNewProject = ::startVideoSelection,
                onAuthorizeFolder = {
                    folderLauncher.launch(AdvRepository.initialDirectory)
                },
                onRetry = viewModel::loadProjectLibrary,
                onProjectClick = ::openProject,
                modifier = Modifier.padding(innerPadding),
            )
        } else {
            EditorContent(
                uiState = uiState,
                viewModel = viewModel,
                onAuthorizeFolder = {
                    folderLauncher.launch(AdvRepository.initialDirectory)
                },
                modifier = Modifier.padding(innerPadding),
            )
        }
    }
}

@Composable
private fun EditorContent(
    uiState: EditorUiState,
    viewModel: EditorViewModel,
    onAuthorizeFolder: () -> Unit,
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
                fontWeight = FontWeight.SemiBold,
            )
            VideoPlayer(
                video = video,
                initialPositionMs = uiState.playbackPositionMs,
                seekRequest = uiState.seekRequest,
                onPlaybackPositionChanged = viewModel::updatePlaybackPosition,
                onVideoDurationChanged = viewModel::updateVideoDuration,
            )
        }

        if (uiState.loadError != null) {
            Text(uiState.loadError, color = MaterialTheme.colorScheme.error)
            TextButton(onClick = viewModel::retryLoad, enabled = !uiState.isBusy) {
                Text(stringResource(R.string.retry_adv_load))
            }
        }

        if (uiState.needsFolderAccess) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = EditorCorner,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.folder_access_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(R.string.folder_access_description),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedButton(
                        onClick = onAuthorizeFolder,
                        shape = EditorCorner,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.authorize_folder))
                    }
                }
            }
        }

        DescriptionEditor(
            uiState = uiState,
            enabled = uiState.canEdit,
            onDescriptionTextChanged = viewModel::updateDescriptionText,
            onDescriptionTimeChanged = viewModel::updateDescriptionTime,
            onSaveDescription = { viewModel.saveDescription() },
            onEditDescription = viewModel::editDescription,
            onCancelDescriptionEditing = viewModel::cancelDescriptionEditing,
            onDeleteDescription = viewModel::deleteDescription,
            onDeleteDescriptionById = viewModel::deleteDescription,
        )
        Button(
            onClick = viewModel::saveAdv,
            shape = EditorCorner,
            enabled = uiState.canEdit && (uiState.hasUnsavedChanges || uiState.hasDraftChanges),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text(stringResource(if (uiState.isSaving) R.string.saving_project else R.string.save_project))
        }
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
    onDeleteDescriptionById: (Long) -> Unit,
) {
    val isEditing = uiState.editingDescriptionId != null
    val timeText = if (uiState.descriptionFollowsPlayback) {
        AdvTime.format(uiState.playbackPositionMs)
    } else {
        uiState.descriptionTimeText
    }
    val canSaveDescription = enabled && uiState.descriptionText.isNotBlank()
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
        disabledBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
        focusedContainerColor = MaterialTheme.colorScheme.surface,
        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = EditorCorner,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            ),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            Text(
                text = stringResource(
                    if (isEditing) R.string.edit_description else R.string.new_description,
                ),
                style = MaterialTheme.typography.titleMedium,
            )
            OutlinedTextField(
                value = uiState.descriptionText,
                onValueChange = onDescriptionTextChanged,
                enabled = enabled,
                label = { Text(stringResource(R.string.description_text)) },
                placeholder = { Text(stringResource(R.string.description_placeholder)) },
                minLines = 3,
                shape = EditorCorner,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = stringResource(R.string.description_time),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = timeText,
                    onValueChange = onDescriptionTimeChanged,
                    enabled = enabled,
                    singleLine = true,
                    shape = EditorCorner,
                    colors = fieldColors,
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxHeight()
                        .heightIn(min = 56.dp),
                )
                OutlinedButton(
                    onClick = onSaveDescription,
                    shape = EditorCorner,
                    enabled = canSaveDescription,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                        contentColor = MaterialTheme.colorScheme.primary,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (canSaveDescription) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .heightIn(min = 56.dp),
                ) {
                    Text(
                        stringResource(
                            if (isEditing) R.string.save_changes else R.string.add_description,
                        ),
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Text(
                text = stringResource(R.string.description_time_format),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 16.dp),
            )
            if (isEditing) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(
                        onClick = onCancelDescriptionEditing,
                        enabled = enabled,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.cancel_editing))
                    }
                    TextButton(
                        onClick = onDeleteDescription,
                        enabled = enabled,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = stringResource(R.string.delete_description),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
            }
        }

        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
                Text(
                    text = stringResource(R.string.description_list, uiState.descriptions.size),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                if (uiState.hasUnsavedChanges || uiState.hasDraftChanges) {
                    Text(
                        text = stringResource(R.string.unsaved_descriptions),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.End,
                    )
                }
            }
            if (uiState.descriptions.isEmpty()) {
                Text(
                    text = stringResource(R.string.no_audio_descriptions),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                uiState.descriptions.forEachIndexed { index, description ->
                    if (index > 0) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                    }
                    DescriptionItem(
                        number = index + 1,
                        description = description,
                        selected = description.id == uiState.editingDescriptionId,
                        enabled = enabled,
                        onClick = { onEditDescription(description.id) },
                        onDelete = { onDeleteDescriptionById(description.id) },
                    )
                }
            }
        }
    }

@Composable
private fun DescriptionItem(
    number: Int,
    description: AudioDescription,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val deleteDescriptionLabel = stringResource(
        R.string.delete_description_item,
        number,
    )

    Surface(
        onClick = onClick,
        enabled = enabled,
        color = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        shape = RectangleShape,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .heightIn(min = 64.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surface,
                    ),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "$number · ${AdvTime.format(description.timeMs)}",
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    text = description.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(
                onClick = onDelete,
                enabled = enabled,
                modifier = Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .align(Alignment.CenterVertically)
                    .semantics {
                        contentDescription = deleteDescriptionLabel
                    },
            ) {
                Text(
                    text = stringResource(R.string.delete_description),
                    color = MaterialTheme.colorScheme.error,
                )
            }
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
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shape = EditorCorner,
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
                        textAlign = TextAlign.Center,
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
            .aspectRatio(16f / 9f)
            .clip(EditorCorner),
    )
}

@Preview(showBackground = true)
@Composable
private fun DescriptionEditorPreview() {
    ADVEditorTheme {
        DescriptionEditor(
            uiState = EditorUiState(),
            enabled = false,
            onDescriptionTextChanged = {},
            onDescriptionTimeChanged = {},
            onSaveDescription = {},
            onEditDescription = {},
            onCancelDescriptionEditing = {},
            onDeleteDescription = {},
            onDeleteDescriptionById = {},
        )
    }
}

private const val SEEK_INCREMENT_MS = 10_000L
private val EditorCorner = RoundedCornerShape(8.dp)
private const val PLAYBACK_POSITION_UPDATE_MS = 250L

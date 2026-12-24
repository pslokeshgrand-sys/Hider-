package com.example

import android.app.Activity
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.preferences.ThemeMode
import com.example.security.BiometricHelper
import com.example.ui.components.FloatingLiquidBottomBar
import com.example.ui.components.GlassBackdrop
import com.example.ui.components.GlassTab
import com.example.ui.screens.AuthLockScreen
import com.example.ui.screens.BackupScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.MediaViewerScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.screens.RestoreScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.GlassVaultTheme
import com.example.ui.viewmodel.MainViewModel

private object Routes {
    const val HOME = "home"
    const val VAULT = "vault"
    const val BACKUP = "backup"
    const val PROFILE = "profile"
    const val RESTORE = "restore"
    const val ALBUM = "album/{albumId}"
    const val VIEWER = "viewer/{mediaId}"

    fun album(id: String) = "album/$id"
    fun viewer(id: String) = "viewer/$id"
}

class MainActivity : FragmentActivity() {

    private val container by lazy { (application as GlassVaultApp).container }
    @Volatile
    private var configuredAutoLockSeconds: Int = 30

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val viewModel: MainViewModel = viewModel(factory = MainViewModel.Factory(container))
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            LaunchedEffect(settings.autoLockSeconds) {
                configuredAutoLockSeconds = settings.autoLockSeconds
            }

            LaunchedEffect(settings.screenshotProtection) {
                if (settings.screenshotProtection) {
                    window.setFlags(
                        WindowManager.LayoutParams.FLAG_SECURE,
                        WindowManager.LayoutParams.FLAG_SECURE
                    )
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            val darkTheme = when (settings.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            GlassVaultTheme(darkTheme = darkTheme) {
                GlassVaultRoot(
                    activity = this,
                    viewModel = viewModel
                )
            }
        }
    }

    override fun onStop() {
        super.onStop()
        container.sessionManager.onAppBackgrounded()
    }

    override fun onStart() {
        super.onStart()
        container.sessionManager.onAppForegrounded(configuredAutoLockSeconds)
    }
}

@Composable
private fun GlassVaultRoot(
    activity: FragmentActivity,
    viewModel: MainViewModel
) {
    val lockState by viewModel.lockState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val allMedia by viewModel.allMedia.collectAsStateWithLifecycle()
    val photoCount by viewModel.photoCount.collectAsStateWithLifecycle()
    val videoCount by viewModel.videoCount.collectAsStateWithLifecycle()
    val totalBytes by viewModel.totalStorageBytes.collectAsStateWithLifecycle()
    val googleAccount by viewModel.googleAccount.collectAsStateWithLifecycle()
    val backupHistory by viewModel.backupHistory.collectAsStateWithLifecycle()
    val lastBackup by viewModel.lastSuccessfulBackup.collectAsStateWithLifecycle()
    val backupProgress by viewModel.backupProgress.collectAsStateWithLifecycle()
    val restoreFlowState by viewModel.restoreState.collectAsStateWithLifecycle()
    val isImporting by viewModel.isImporting.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()
    var pendingImportAlbumId by remember { mutableStateOf<String?>(null) }
    var navigateToRestoreAfterSetup by remember { mutableStateOf(false) }

    val biometricAvailable = remember(activity) {
        BiometricHelper.isBiometricAvailable(activity)
    }

    // Zero-permission Android Photo Picker supporting photos & videos (JPG, PNG, WEBP, MP4, etc.)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 50)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importMedia(uris, pendingImportAlbumId)
        }
        pendingImportAlbumId = null
    }

    // Official Google Drive OAuth consent resolution launcher
    val driveAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.onDriveAuthorizationActivityResult(result.data)
        } else {
            viewModel.emitMessage("Google Drive authorization cancelled")
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.authResolutionRequests.collect { request ->
            driveAuthLauncher.launch(request)
        }
    }

    LaunchedEffect(lockState.isUnlocked, lockState.pendingRecoveryKeyReveal, navigateToRestoreAfterSetup) {
        if (lockState.isUnlocked && lockState.pendingRecoveryKeyReveal == null && navigateToRestoreAfterSetup) {
            navigateToRestoreAfterSetup = false
            navController.navigate(Routes.RESTORE)
        }
    }

    val launchImport: (String?) -> Unit = { albumId ->
        pendingImportAlbumId = albumId
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
        )
    }

    val triggerBiometric: () -> Unit = {
        BiometricHelper.showBiometricPrompt(
            activity = activity,
            title = "Unlock Glass Vault",
            subtitle = "Verify your identity to access encrypted media",
            negativeButtonText = "Use PIN",
            onSuccess = { viewModel.unlockWithBiometricSuccess() },
            onError = { err -> viewModel.emitMessage(err) }
        )
    }

    if (!lockState.isUnlocked || lockState.pendingRecoveryKeyReveal != null) {
        Box(modifier = Modifier.fillMaxSize()) {
            AuthLockScreen(
                lockState = lockState,
                biometricEnabled = settings.biometricEnabled,
                biometricAvailable = biometricAvailable,
                onSetupPinComplete = { pin -> viewModel.setupNewPin(pin) },
                onUnlockWithPin = { pin -> viewModel.unlockWithPin(pin) },
                onRequestBiometric = triggerBiometric,
                onAcknowledgeRecoveryKey = { viewModel.acknowledgeRecoveryKey() },
                onCopyMessage = { viewModel.emitMessage(it) },
                onRestoreShortcut = { navigateToRestoreAfterSetup = true }
            )
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(16.dp)
            )
        }
        return
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.HOME
    val showBottomBar = currentRoute in setOf(Routes.HOME, Routes.VAULT, Routes.BACKUP, Routes.PROFILE) ||
        currentRoute.startsWith("album/")

    GlassBackdrop {
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                modifier = Modifier.fillMaxSize()
            ) {
                composable(Routes.HOME) {
                    HomeDashboardScreen(
                        displayName = settings.displayName,
                        photoCount = photoCount,
                        videoCount = videoCount,
                        totalStorageBytes = totalBytes,
                        recentMedia = allMedia,
                        googleAccount = googleAccount,
                        lastBackup = lastBackup,
                        backupProgress = backupProgress,
                        isImporting = isImporting,
                        thumbnailLoader = { viewModel.loadDecryptedThumbnail(it) },
                        onQuickImport = { launchImport(null) },
                        onQuickBackup = {
                            if (googleAccount.email.isNullOrBlank()) {
                                navController.navigate(Routes.BACKUP) {
                                    popUpTo(Routes.HOME) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            } else {
                                viewModel.triggerManualBackup()
                            }
                        },
                        onOpenVault = {
                            navController.navigate(Routes.VAULT) {
                                popUpTo(Routes.HOME) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onOpenBackupTab = {
                            navController.navigate(Routes.BACKUP) {
                                popUpTo(Routes.HOME) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onOpenMedia = { item -> navController.navigate(Routes.viewer(item.id)) },
                        onLockNow = { viewModel.lockNow() }
                    )
                }

                composable(Routes.VAULT) {
                    VaultScreen(
                        albums = albums,
                        mediaItems = allMedia,
                        sortOrder = settings.albumSortOrder,
                        isImporting = isImporting,
                        thumbnailLoader = { viewModel.loadDecryptedThumbnail(it) },
                        onImportMedia = { albumId -> launchImport(albumId) },
                        onOpenMedia = { item -> navController.navigate(Routes.viewer(item.id)) },
                        onOpenAlbum = { album -> navController.navigate(Routes.album(album.id)) },
                        onCreateAlbum = { viewModel.createAlbum(it) },
                        onRenameAlbum = { id, name -> viewModel.renameAlbum(id, name) },
                        onDeleteAlbum = { viewModel.deleteAlbum(it) },
                        onMoveItems = { ids, albumId -> viewModel.moveItemsToAlbum(ids, albumId) },
                        onExportItems = { viewModel.exportItems(it) },
                        onDeleteItems = { viewModel.deleteItems(it) },
                        onChangeSortOrder = { viewModel.setAlbumSortOrder(it) }
                    )
                }

                composable(
                    route = Routes.ALBUM,
                    arguments = listOf(navArgument("albumId") { type = NavType.StringType })
                ) { entry ->
                    val albumId = entry.arguments?.getString("albumId")
                    val album = albums.firstOrNull { it.id == albumId }
                    VaultScreen(
                        albums = albums,
                        mediaItems = allMedia,
                        sortOrder = settings.albumSortOrder,
                        isImporting = isImporting,
                        thumbnailLoader = { viewModel.loadDecryptedThumbnail(it) },
                        onImportMedia = { launchImport(albumId) },
                        onOpenMedia = { item -> navController.navigate(Routes.viewer(item.id)) },
                        onOpenAlbum = { },
                        onCreateAlbum = { viewModel.createAlbum(it) },
                        onRenameAlbum = { id, name -> viewModel.renameAlbum(id, name) },
                        onDeleteAlbum = {
                            viewModel.deleteAlbum(it)
                            navController.popBackStack()
                        },
                        onMoveItems = { ids, target -> viewModel.moveItemsToAlbum(ids, target) },
                        onExportItems = { viewModel.exportItems(it) },
                        onDeleteItems = { viewModel.deleteItems(it) },
                        onChangeSortOrder = { viewModel.setAlbumSortOrder(it) },
                        activeAlbum = album,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.VIEWER,
                    arguments = listOf(navArgument("mediaId") { type = NavType.StringType })
                ) { entry ->
                    val mediaId = entry.arguments?.getString("mediaId")
                    val item = allMedia.firstOrNull { it.id == mediaId }
                    if (item != null) {
                        MediaViewerScreen(
                            item = item,
                            loadPhotoBytes = { viewModel.loadDecryptedPhoto(it) },
                            prepareVideoFile = { viewModel.prepareVideoPlaybackFile(it) },
                            wipeTempFile = { viewModel.secureDeleteTempFile(it) },
                            onExport = { viewModel.exportItems(listOf(item.id)) },
                            onDelete = {
                                viewModel.deleteItems(listOf(item.id))
                                navController.popBackStack()
                            },
                            onBack = { navController.popBackStack() }
                        )
                    } else {
                        LaunchedEffect(Unit) { navController.popBackStack() }
                    }
                }

                composable(Routes.BACKUP) {
                    BackupScreen(
                        googleAccount = googleAccount,
                        settings = settings,
                        lastBackup = lastBackup,
                        backupHistory = backupHistory,
                        backupProgress = backupProgress,
                        recoveryKeyProvider = { viewModel.getCurrentRecoveryKey() },
                        onConnectGoogle = { viewModel.connectGoogleAccount(activity) },
                        onDisconnectGoogle = { viewModel.disconnectGoogleAccount() },
                        onBackupNow = { viewModel.triggerManualBackup() },
                        onToggleAutoBackup = { viewModel.setAutoBackupEnabled(it) },
                        onToggleWifiOnly = { viewModel.setBackupWifiOnly(it) },
                        onOpenRestore = {
                            viewModel.resetRestoreState()
                            navController.navigate(Routes.RESTORE)
                        },
                        onMessage = { viewModel.emitMessage(it) }
                    )
                }

                composable(Routes.RESTORE) {
                    RestoreScreen(
                        googleAccount = googleAccount,
                        restoreState = restoreFlowState,
                        onConnectGoogle = { viewModel.connectGoogleAccount(activity) },
                        onFetchManifest = { key -> viewModel.fetchCloudBackupsForRestore(key) },
                        onToggleRestoreAll = { viewModel.toggleRestoreAll(it) },
                        onToggleAlbum = { viewModel.toggleRestoreAlbum(it) },
                        onStartRestore = { key -> viewModel.startRestore(key) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.PROFILE) {
                    ProfileSettingsScreen(
                        settings = settings,
                        googleAccount = googleAccount,
                        photoCount = photoCount,
                        videoCount = videoCount,
                        totalStorageBytes = totalBytes,
                        biometricAvailable = biometricAvailable,
                        onChangeDisplayName = { viewModel.setDisplayName(it) },
                        onChangePin = { cur, next -> viewModel.changePin(cur, next) },
                        onToggleBiometric = { viewModel.setBiometricEnabled(it) },
                        onSetAutoLockSeconds = { viewModel.setAutoLockSeconds(it) },
                        onToggleScreenshotProtection = { viewModel.setScreenshotProtection(it) },
                        onSetThemeMode = { viewModel.setThemeMode(it) },
                        onToggleAutoBackup = { viewModel.setAutoBackupEnabled(it) },
                        onSetBackupFrequency = { viewModel.setBackupFrequency(it) },
                        onExportAll = { viewModel.exportAllItems() },
                        onOpenRestore = {
                            viewModel.resetRestoreState()
                            navController.navigate(Routes.RESTORE)
                        },
                        onLockNow = { viewModel.lockNow() }
                    )
                }
            }

            if (showBottomBar) {
                FloatingLiquidBottomBar(
                    currentRoute = currentRoute,
                    onSelectTab = { tab: GlassTab ->
                        navController.navigate(tab.route) {
                            popUpTo(Routes.HOME) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = if (showBottomBar) 92.dp else 16.dp, start = 16.dp, end = 16.dp)
            )
        }
    }
}

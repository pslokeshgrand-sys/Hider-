package com.example.ui.viewmodel

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.drive.DriveAuthOutcome
import com.example.data.drive.DriveBackupManifest
import com.example.data.local.AlbumEntity
import com.example.data.local.BackupRecordEntity
import com.example.data.local.MediaItemEntity
import com.example.data.preferences.AlbumSortOrder
import com.example.data.preferences.BackupFrequency
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.VaultSettings
import com.example.data.repository.RestoreResult
import com.example.di.AppContainer
import com.example.security.CryptoEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class BackupProgressState(
    val isRunning: Boolean = false,
    val progress: Float = 0f,
    val stage: String = ""
)

data class RestoreFlowState(
    val isLoadingManifest: Boolean = false,
    val manifest: DriveBackupManifest? = null,
    val selectedAlbumIds: Set<String> = emptySet(),
    val restoreAll: Boolean = true,
    val isRestoring: Boolean = false,
    val progress: Float = 0f,
    val stage: String = "",
    val error: String? = null,
    val completedResult: RestoreResult? = null
)

data class LockUiState(
    val isPinConfigured: Boolean = false,
    val isUnlocked: Boolean = false,
    val pendingRecoveryKeyReveal: String? = null,
    val errorMessage: String? = null,
    val lockoutRemainingSeconds: Int = 0
)

data class GoogleAccountState(
    val email: String? = null,
    val displayName: String? = null,
    val isOAuthConfigured: Boolean = false
)

enum class PendingDriveAction { NONE, BACKUP, RESTORE_FETCH }

class MainViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val securityPrefs = container.securityPreferences
    private val sessionManager = container.sessionManager
    private val settingsStore = container.settingsStore
    private val vaultRepo = container.vaultRepository
    private val backupRepo = container.backupRepository
    private val authManager = container.googleAuthManager

    val settings: StateFlow<VaultSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, VaultSettings())

    val albums: StateFlow<List<AlbumEntity>> = vaultRepo.allAlbums
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allMedia: StateFlow<List<MediaItemEntity>> = vaultRepo.allMedia
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val photoCount: StateFlow<Int> = vaultRepo.photoCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val videoCount: StateFlow<Int> = vaultRepo.videoCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val totalStorageBytes: StateFlow<Long> = vaultRepo.totalStorageBytes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val backupHistory: StateFlow<List<BackupRecordEntity>> = backupRepo.backupHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val lastSuccessfulBackup: StateFlow<BackupRecordEntity?> = backupRepo.lastSuccessfulBackup
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _lockState = MutableStateFlow(
        LockUiState(
            isPinConfigured = securityPrefs.isPinConfigured,
            isUnlocked = sessionManager.isUnlocked.value,
            lockoutRemainingSeconds = remainingLockoutSeconds()
        )
    )
    val lockState: StateFlow<LockUiState> = _lockState.asStateFlow()

    private val _googleAccount = MutableStateFlow(
        GoogleAccountState(
            email = authManager.connectedEmail,
            displayName = authManager.connectedName,
            isOAuthConfigured = authManager.isOAuthConfigured
        )
    )
    val googleAccount: StateFlow<GoogleAccountState> = _googleAccount.asStateFlow()

    private val _backupProgress = MutableStateFlow(BackupProgressState())
    val backupProgress: StateFlow<BackupProgressState> = _backupProgress.asStateFlow()

    private val _restoreState = MutableStateFlow(RestoreFlowState())
    val restoreState: StateFlow<RestoreFlowState> = _restoreState.asStateFlow()

    private val _isImporting = MutableStateFlow(false)
    val isImporting: StateFlow<Boolean> = _isImporting.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private val _authResolutionRequests = MutableSharedFlow<IntentSenderRequest>(extraBufferCapacity = 2)
    val authResolutionRequests: SharedFlow<IntentSenderRequest> = _authResolutionRequests.asSharedFlow()

    private var pendingDriveAction = PendingDriveAction.NONE
    private var pendingRestoreKey: String? = null
    private var cachedAccessToken: String? = null

    init {
        viewModelScope.launch {
            sessionManager.isUnlocked.collect { unlocked ->
                _lockState.update {
                    it.copy(
                        isUnlocked = unlocked,
                        isPinConfigured = securityPrefs.isPinConfigured
                    )
                }
            }
        }
        startLockoutTickerIfNeeded()
    }

    // ---- PIN & Security ----

    fun setupNewPin(pin: String) {
        securityPrefs.savePin(pin)
        sessionManager.unlock()
        val recoveryKey = securityPrefs.getOrCreateRecoveryKeyPhrase()
        _lockState.update {
            it.copy(
                isPinConfigured = true,
                isUnlocked = true,
                pendingRecoveryKeyReveal = recoveryKey,
                errorMessage = null,
                lockoutRemainingSeconds = 0
            )
        }
    }

    fun acknowledgeRecoveryKey() {
        securityPrefs.markRecoveryKeyAcknowledged(true)
        _lockState.update { it.copy(pendingRecoveryKeyReveal = null) }
    }

    fun getCurrentRecoveryKey(): String = securityPrefs.getOrCreateRecoveryKeyPhrase()

    fun unlockWithPin(pin: String): Boolean {
        val remaining = remainingLockoutSeconds()
        if (remaining > 0) {
            _lockState.update { it.copy(lockoutRemainingSeconds = remaining, errorMessage = "Locked out for ${remaining}s") }
            startLockoutTickerIfNeeded()
            return false
        }
        return if (securityPrefs.verifyPin(pin)) {
            securityPrefs.resetFailedAttempts()
            sessionManager.unlock()
            _lockState.update { it.copy(isUnlocked = true, errorMessage = null, lockoutRemainingSeconds = 0) }
            true
        } else {
            val lockoutUntil = securityPrefs.recordFailedAttempt()
            val sec = ((lockoutUntil - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(0)
            _lockState.update {
                it.copy(
                    errorMessage = if (sec > 0) "Too many attempts. Try again in ${sec}s." else "Incorrect PIN",
                    lockoutRemainingSeconds = sec
                )
            }
            if (sec > 0) startLockoutTickerIfNeeded()
            false
        }
    }

    fun unlockWithBiometricSuccess() {
        securityPrefs.resetFailedAttempts()
        sessionManager.unlock()
        _lockState.update { it.copy(isUnlocked = true, errorMessage = null, lockoutRemainingSeconds = 0) }
    }

    fun changePin(currentPin: String, newPin: String): Boolean {
        if (!securityPrefs.verifyPin(currentPin)) return false
        securityPrefs.savePin(newPin)
        emitMessage("PIN updated securely")
        return true
    }

    fun lockNow() {
        vaultRepo.clearPlaybackTempFiles()
        sessionManager.lock()
    }

    fun onAppBackgrounded() {
        sessionManager.onAppBackgrounded()
    }

    fun onAppForegrounded() {
        sessionManager.onAppForegrounded(settings.value.autoLockSeconds)
    }

    private fun remainingLockoutSeconds(): Int {
        val until = securityPrefs.lockoutUntilEpochMs
        val diff = until - System.currentTimeMillis()
        return if (diff > 0) ((diff + 999L) / 1000L).toInt() else 0
    }

    private fun startLockoutTickerIfNeeded() {
        if (remainingLockoutSeconds() <= 0) return
        viewModelScope.launch {
            while (true) {
                val rem = remainingLockoutSeconds()
                _lockState.update { it.copy(lockoutRemainingSeconds = rem) }
                if (rem <= 0) {
                    _lockState.update { it.copy(errorMessage = null) }
                    break
                }
                delay(1000L)
            }
        }
    }

    // ---- Vault Operations ----

    fun importMedia(uris: List<Uri>, targetAlbumId: String? = null) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isImporting.value = true
            try {
                val summary = vaultRepo.importUris(uris, targetAlbumId)
                val msg = buildString {
                    append("Encrypted & imported ${summary.importedCount} item(s)")
                    if (summary.duplicateSkippedCount > 0) {
                        append(" • ${summary.duplicateSkippedCount} duplicate(s) skipped")
                    }
                    if (summary.failedCount > 0) {
                        append(" • ${summary.failedCount} failed")
                    }
                }
                emitMessage(msg)
            } finally {
                _isImporting.value = false
            }
        }
    }

    fun createAlbum(name: String) {
        viewModelScope.launch {
            runCatching { vaultRepo.createAlbum(name) }
                .onSuccess { emitMessage("Created album \"${it.name}\"") }
                .onFailure { emitMessage(it.message ?: "Could not create album") }
        }
    }

    fun renameAlbum(albumId: String, newName: String) {
        viewModelScope.launch {
            runCatching { vaultRepo.renameAlbum(albumId, newName) }
                .onSuccess { emitMessage("Album renamed") }
                .onFailure { emitMessage(it.message ?: "Rename failed") }
        }
    }

    fun deleteAlbum(albumId: String) {
        viewModelScope.launch {
            vaultRepo.deleteAlbum(albumId)
            emitMessage("Album removed (media kept in vault)")
        }
    }

    fun moveItemsToAlbum(ids: List<String>, albumId: String?) {
        viewModelScope.launch {
            vaultRepo.moveItemsToAlbum(ids, albumId)
            emitMessage("Moved ${ids.size} item(s)")
        }
    }

    fun deleteItems(ids: List<String>) {
        viewModelScope.launch {
            vaultRepo.deleteItems(ids)
            emitMessage("Securely wiped ${ids.size} item(s)")
        }
    }

    fun exportItems(ids: List<String>) {
        viewModelScope.launch {
            val exported = vaultRepo.exportItemsToDeviceGallery(ids)
            emitMessage("Exported $exported item(s) to Pictures/Movies • GlassVault")
        }
    }

    fun exportAllItems() {
        val ids = allMedia.value.map { it.id }
        if (ids.isEmpty()) {
            emitMessage("Vault is empty")
            return
        }
        exportItems(ids)
    }

    suspend fun loadDecryptedThumbnail(item: MediaItemEntity): ByteArray? =
        vaultRepo.loadDecryptedThumbnailBytes(item)

    suspend fun loadDecryptedPhoto(item: MediaItemEntity): ByteArray =
        vaultRepo.loadDecryptedPhotoBytes(item)

    suspend fun prepareVideoPlaybackFile(item: MediaItemEntity): File =
        vaultRepo.decryptVideoToTempPlaybackFile(item)

    fun secureDeleteTempFile(file: File) {
        vaultRepo.secureDeleteFile(file)
    }

    // ---- Google OAuth & Cloud Backup ----

    fun connectGoogleAccount(activity: Activity) {
        viewModelScope.launch {
            authManager.signInWithGoogle(activity)
                .onSuccess { (email, name) ->
                    _googleAccount.update {
                        it.copy(email = email, displayName = name, isOAuthConfigured = authManager.isOAuthConfigured)
                    }
                    emitMessage("Connected $email")
                }
                .onFailure { err ->
                    emitMessage(err.message ?: "Google Sign-In failed")
                }
        }
    }

    fun disconnectGoogleAccount() {
        authManager.disconnect()
        cachedAccessToken = null
        _googleAccount.update { it.copy(email = null, displayName = null) }
        viewModelScope.launch {
            settingsStore.setAutoBackupEnabled(false)
            backupRepo.scheduleAutomaticBackup(false, BackupFrequency.DAILY, true)
        }
        emitMessage("Google account disconnected")
    }

    fun triggerManualBackup() {
        if (!authManager.isOAuthConfigured) {
            emitMessage("Configure GOOGLE_OAUTH_CLIENT_ID to authorize Google Drive backups.")
            return
        }
        if (allMedia.value.isEmpty()) {
            emitMessage("Import at least one photo or video before backing up.")
            return
        }
        viewModelScope.launch {
            pendingDriveAction = PendingDriveAction.BACKUP
            val token = cachedAccessToken
            if (!token.isNullOrBlank()) {
                executeBackupWithToken(token)
                return@launch
            }
            when (val outcome = authManager.requestDriveAccessToken()) {
                is DriveAuthOutcome.Authorized -> {
                    cachedAccessToken = outcome.accessToken
                    executeBackupWithToken(outcome.accessToken)
                }
                is DriveAuthOutcome.ResolutionRequired -> {
                    _authResolutionRequests.tryEmit(outcome.intentSenderRequest)
                }
                is DriveAuthOutcome.Error -> {
                    pendingDriveAction = PendingDriveAction.NONE
                    emitMessage(outcome.message)
                }
            }
        }
    }

    fun fetchCloudBackupsForRestore(recoveryKeyInput: String) {
        if (!CryptoEngine.isValidRecoveryKey(recoveryKeyInput)) {
            _restoreState.update { it.copy(error = "Enter a valid recovery key (at least 16 characters).") }
            return
        }
        if (!authManager.isOAuthConfigured) {
            _restoreState.update {
                it.copy(error = "Google OAuth Web Client ID is not configured. Add GOOGLE_OAUTH_CLIENT_ID to connect Drive.")
            }
            return
        }
        pendingRestoreKey = recoveryKeyInput.trim()
        viewModelScope.launch {
            pendingDriveAction = PendingDriveAction.RESTORE_FETCH
            _restoreState.update { it.copy(isLoadingManifest = true, error = null) }
            val token = cachedAccessToken
            if (!token.isNullOrBlank()) {
                executeFetchManifest(token, pendingRestoreKey.orEmpty())
                return@launch
            }
            when (val outcome = authManager.requestDriveAccessToken()) {
                is DriveAuthOutcome.Authorized -> {
                    cachedAccessToken = outcome.accessToken
                    executeFetchManifest(outcome.accessToken, pendingRestoreKey.orEmpty())
                }
                is DriveAuthOutcome.ResolutionRequired -> {
                    _authResolutionRequests.tryEmit(outcome.intentSenderRequest)
                }
                is DriveAuthOutcome.Error -> {
                    pendingDriveAction = PendingDriveAction.NONE
                    _restoreState.update { it.copy(isLoadingManifest = false, error = outcome.message) }
                }
            }
        }
    }

    fun onDriveAuthorizationActivityResult(data: Intent?) {
        val outcome = authManager.parseActivityResultIntent(data)
        when (outcome) {
            is DriveAuthOutcome.Authorized -> {
                cachedAccessToken = outcome.accessToken
                val action = pendingDriveAction
                pendingDriveAction = PendingDriveAction.NONE
                viewModelScope.launch {
                    when (action) {
                        PendingDriveAction.BACKUP -> executeBackupWithToken(outcome.accessToken)
                        PendingDriveAction.RESTORE_FETCH -> executeFetchManifest(
                            outcome.accessToken,
                            pendingRestoreKey.orEmpty()
                        )
                        PendingDriveAction.NONE -> Unit
                    }
                }
            }
            is DriveAuthOutcome.Error -> {
                pendingDriveAction = PendingDriveAction.NONE
                _restoreState.update { it.copy(isLoadingManifest = false, error = outcome.message) }
                emitMessage(outcome.message)
            }
            is DriveAuthOutcome.ResolutionRequired -> {
                _authResolutionRequests.tryEmit(outcome.intentSenderRequest)
            }
        }
    }

    private suspend fun executeBackupWithToken(accessToken: String) {
        _backupProgress.value = BackupProgressState(true, 0.02f, "Starting encrypted backup…")
        val result = backupRepo.performBackupNow(accessToken) { progress, stage ->
            _backupProgress.value = BackupProgressState(true, progress, stage)
        }
        _backupProgress.value = BackupProgressState(false, 0f, "")
        result.fold(
            onSuccess = { rec ->
                emitMessage("Verified backup: ${rec.uploadedCount} uploaded, ${rec.skippedDuplicateCount} duplicates skipped")
            },
            onFailure = { err ->
                cachedAccessToken = null
                emitMessage("Backup failed: ${err.message}")
            }
        )
    }

    private suspend fun executeFetchManifest(accessToken: String, recoveryKey: String) {
        _restoreState.update { it.copy(isLoadingManifest = true, error = null) }
        val res = backupRepo.fetchAndDecryptManifest(accessToken, recoveryKey)
        res.fold(
            onSuccess = { manifest ->
                _restoreState.update {
                    it.copy(
                        isLoadingManifest = false,
                        manifest = manifest,
                        selectedAlbumIds = manifest.albums.map { a -> a.id }.toSet(),
                        restoreAll = true,
                        error = null
                    )
                }
            },
            onFailure = { err ->
                _restoreState.update { it.copy(isLoadingManifest = false, error = err.message) }
            }
        )
    }

    fun toggleRestoreAll(restoreAll: Boolean) {
        _restoreState.update { it.copy(restoreAll = restoreAll) }
    }

    fun toggleRestoreAlbum(albumId: String) {
        _restoreState.update { state ->
            val updated = if (albumId in state.selectedAlbumIds) state.selectedAlbumIds - albumId
            else state.selectedAlbumIds + albumId
            state.copy(selectedAlbumIds = updated, restoreAll = false)
        }
    }

    fun startRestore(recoveryKeyInput: String) {
        val manifest = _restoreState.value.manifest ?: return
        val token = cachedAccessToken
        if (token.isNullOrBlank()) {
            _restoreState.update { it.copy(error = "Drive session expired. Please fetch backups again.") }
            return
        }
        val selected = if (_restoreState.value.restoreAll) null else _restoreState.value.selectedAlbumIds
        viewModelScope.launch {
            _restoreState.update { it.copy(isRestoring = true, progress = 0f, stage = "Preparing restore…", error = null) }
            val result = backupRepo.restoreFromManifest(
                accessToken = token,
                recoveryPhrase = recoveryKeyInput,
                manifest = manifest,
                selectedAlbumIds = selected
            ) { pct, stage ->
                _restoreState.update { it.copy(progress = pct, stage = stage) }
            }
            result.fold(
                onSuccess = { summary ->
                    _restoreState.update {
                        it.copy(isRestoring = false, progress = 1f, completedResult = summary, stage = "Done")
                    }
                    emitMessage("Restored ${summary.restoredMediaCount} items and ${summary.restoredAlbumsCount} albums")
                },
                onFailure = { err ->
                    _restoreState.update { it.copy(isRestoring = false, error = err.message) }
                }
            )
        }
    }

    fun resetRestoreState() {
        _restoreState.value = RestoreFlowState()
    }

    // ---- Settings ----

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { settingsStore.setThemeMode(mode) }
    fun setBiometricEnabled(enabled: Boolean) = viewModelScope.launch { settingsStore.setBiometricEnabled(enabled) }
    fun setAutoLockSeconds(seconds: Int) = viewModelScope.launch { settingsStore.setAutoLockSeconds(seconds) }
    fun setScreenshotProtection(enabled: Boolean) = viewModelScope.launch { settingsStore.setScreenshotProtection(enabled) }
    fun setAlbumSortOrder(order: AlbumSortOrder) = viewModelScope.launch { settingsStore.setAlbumSortOrder(order) }
    fun setDisplayName(name: String) = viewModelScope.launch { settingsStore.setDisplayName(name) }

    fun setAutoBackupEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsStore.setAutoBackupEnabled(enabled)
        backupRepo.scheduleAutomaticBackup(enabled, settings.value.backupFrequency, settings.value.backupWifiOnly)
    }

    fun setBackupFrequency(freq: BackupFrequency) = viewModelScope.launch {
        settingsStore.setBackupFrequency(freq)
        backupRepo.scheduleAutomaticBackup(settings.value.autoBackupEnabled, freq, settings.value.backupWifiOnly)
    }

    fun setBackupWifiOnly(wifiOnly: Boolean) = viewModelScope.launch {
        settingsStore.setBackupWifiOnly(wifiOnly)
        backupRepo.scheduleAutomaticBackup(settings.value.autoBackupEnabled, settings.value.backupFrequency, wifiOnly)
    }

    fun emitMessage(msg: String) {
        _snackbarEvents.tryEmit(msg)
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(container) as T
        }
    }
}

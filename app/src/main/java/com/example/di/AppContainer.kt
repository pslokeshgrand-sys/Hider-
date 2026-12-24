package com.example.di

import android.content.Context
import com.example.data.drive.GoogleAuthManager
import com.example.data.drive.GoogleDriveApi
import com.example.data.local.VaultDatabase
import com.example.data.preferences.SettingsStore
import com.example.data.repository.BackupRepository
import com.example.data.repository.VaultRepository
import com.example.security.KeystoreManager
import com.example.security.SecurityPreferences
import com.example.security.SessionManager
import com.squareup.moshi.Moshi

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val moshi: Moshi = Moshi.Builder().build()
    val keystoreManager = KeystoreManager()
    val securityPreferences = SecurityPreferences(appContext, keystoreManager)
    val sessionManager = SessionManager(securityPreferences)
    val settingsStore = SettingsStore(appContext)
    val database = VaultDatabase.create(appContext)

    val googleDriveApi = GoogleDriveApi()
    val googleAuthManager = GoogleAuthManager(appContext, securityPreferences)

    val vaultRepository = VaultRepository(
        context = appContext,
        albumDao = database.albumDao(),
        mediaDao = database.mediaDao(),
        sessionManager = sessionManager
    )

    val backupRepository = BackupRepository(
        context = appContext,
        albumDao = database.albumDao(),
        mediaDao = database.mediaDao(),
        backupDao = database.backupDao(),
        vaultRepository = vaultRepository,
        driveApi = googleDriveApi,
        securityPreferences = securityPreferences,
        sessionManager = sessionManager,
        moshi = moshi
    )
}

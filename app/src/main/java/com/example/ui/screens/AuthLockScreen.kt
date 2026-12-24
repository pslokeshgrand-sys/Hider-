package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.components.GlassBackdrop
import com.example.ui.components.GlassPillBadge
import com.example.ui.components.GlassPinPad
import com.example.ui.components.GlassPrimaryButton
import com.example.ui.components.GlassSecondaryButton
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.LockUiState

@Composable
fun AuthLockScreen(
    lockState: LockUiState,
    biometricEnabled: Boolean,
    biometricAvailable: Boolean,
    onSetupPinComplete: (String) -> Unit,
    onUnlockWithPin: (String) -> Boolean,
    onRequestBiometric: () -> Unit,
    onAcknowledgeRecoveryKey: () -> Unit,
    onCopyMessage: (String) -> Unit,
    onRestoreShortcut: (() -> Unit)? = null
) {
    // Auto-trigger biometric prompt once when opening locked screen
    LaunchedEffect(lockState.isPinConfigured, lockState.isUnlocked, biometricEnabled, biometricAvailable) {
        if (lockState.isPinConfigured && !lockState.isUnlocked && biometricEnabled && biometricAvailable) {
            onRequestBiometric()
        }
    }

    GlassBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = when {
                    lockState.pendingRecoveryKeyReveal != null -> "recovery"
                    !lockState.isPinConfigured -> "setup"
                    else -> "unlock"
                },
                modifier = Modifier.fillMaxSize(),
                label = "auth_stage"
            ) { stage ->
                when (stage) {
                    "recovery" -> RecoveryKeyRevealContent(
                        recoveryKey = lockState.pendingRecoveryKeyReveal.orEmpty(),
                        onCopy = onCopyMessage,
                        onContinue = onAcknowledgeRecoveryKey,
                        onRestoreAfterReinstall = onRestoreShortcut
                    )
                    "setup" -> SetupPinContent(
                        onPinConfirmed = onSetupPinComplete
                    )
                    else -> UnlockPinContent(
                        lockState = lockState,
                        showBiometric = biometricEnabled && biometricAvailable,
                        onUnlockWithPin = onUnlockWithPin,
                        onRequestBiometric = onRequestBiometric
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupPinContent(
    onPinConfirmed: (String) -> Unit
) {
    val glass = LocalGlassPalette.current
    var firstPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var confirming by remember { mutableStateOf(false) }
    var mismatchError by remember { mutableStateOf<String?>(null) }

    val activePin = if (confirming) confirmPin else firstPin
    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_vault_shield) else null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .border(1.5.dp, glass.borderTopLeft.copy(alpha = 0.6f), CircleShape)
        ) {
            AsyncImage(
                model = R.drawable.img_vault_shield,
                contentDescription = "Glass Vault shield",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(Modifier.height(16.dp))
        GlassPillBadge(
            text = "AES-256-GCM • Keystore",
            color = glass.accentGlow,
            icon = Icons.Default.Shield
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = if (confirming) "Confirm Your PIN" else "Create 6-Digit PIN",
            style = MaterialTheme.typography.headlineMedium,
            color = glass.onGlassPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (confirming) {
                "Re-enter your PIN to finalize your encrypted vault."
            } else {
                "Every photo and video is encrypted locally before storage or backup."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = glass.onGlassSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 320.dp)
        )

        Spacer(Modifier.height(12.dp))
        if (mismatchError != null) {
            Text(
                text = mismatchError.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = glass.statusError,
                fontWeight = FontWeight.SemiBold
            )
        } else {
            Spacer(Modifier.height(16.dp))
        }

        Spacer(Modifier.height(16.dp))
        GlassPinPad(
            pinLength = activePin.length,
            showBiometric = false,
            onDigit = { digit ->
                mismatchError = null
                if (!confirming) {
                    if (firstPin.length < 6) {
                        firstPin += digit
                        if (firstPin.length == 6) {
                            confirming = true
                        }
                    }
                } else {
                    if (confirmPin.length < 6) {
                        confirmPin += digit
                        if (confirmPin.length == 6) {
                            if (confirmPin == firstPin) {
                                onPinConfirmed(confirmPin)
                            } else {
                                mismatchError = "PINs did not match. Please try again."
                                firstPin = ""
                                confirmPin = ""
                                confirming = false
                            }
                        }
                    }
                }
            },
            onBackspace = {
                if (confirming) {
                    if (confirmPin.isNotEmpty()) confirmPin = confirmPin.dropLast(1)
                    else confirming = false
                } else if (firstPin.isNotEmpty()) {
                    firstPin = firstPin.dropLast(1)
                }
            }
        )
    }
}

@Composable
private fun UnlockPinContent(
    lockState: LockUiState,
    showBiometric: Boolean,
    onUnlockWithPin: (String) -> Boolean,
    onRequestBiometric: () -> Unit
) {
    val glass = LocalGlassPalette.current
    var enteredPin by remember { mutableStateOf("") }
    val lockedOut = lockState.lockoutRemainingSeconds > 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(glass.cardFillTop, CircleShape)
                .border(1.2.dp, glass.borderTopLeft.copy(alpha = 0.55f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = "Vault locked",
                tint = glass.accentGlow,
                modifier = Modifier.size(32.dp)
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "Glass Vault",
            style = MaterialTheme.typography.headlineMedium,
            color = glass.onGlassPrimary
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (lockedOut) {
                "Locked out • retry in ${lockState.lockoutRemainingSeconds}s"
            } else {
                "Enter your 6-digit PIN to unlock"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = if (lockedOut) glass.statusError else glass.onGlassSecondary
        )
        Spacer(Modifier.height(8.dp))
        if (!lockedOut && lockState.errorMessage != null) {
            Text(
                text = lockState.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = glass.statusError,
                fontWeight = FontWeight.SemiBold
            )
        } else {
            Spacer(Modifier.height(16.dp))
        }

        Spacer(Modifier.height(18.dp))
        GlassPinPad(
            pinLength = enteredPin.length,
            showBiometric = showBiometric,
            enabled = !lockedOut,
            onDigit = { digit ->
                if (enteredPin.length < 6) {
                    enteredPin += digit
                    if (enteredPin.length == 6) {
                        val ok = onUnlockWithPin(enteredPin)
                        if (!ok) enteredPin = ""
                    }
                }
            },
            onBackspace = {
                if (enteredPin.isNotEmpty()) enteredPin = enteredPin.dropLast(1)
            },
            onBiometricClick = onRequestBiometric
        )
    }
}

@Composable
private fun RecoveryKeyRevealContent(
    recoveryKey: String,
    onCopy: (String) -> Unit,
    onContinue: () -> Unit,
    onRestoreAfterReinstall: (() -> Unit)?
) {
    val glass = LocalGlassPalette.current
    val clipboard = LocalClipboardManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        LiquidGlassCard(
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
            contentPadding = PaddingValues(24.dp),
            elevated = true
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = glass.accentGlow,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Save Your Recovery Key",
                    style = MaterialTheme.typography.headlineSmall,
                    color = glass.onGlassPrimary
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Your cloud backups are encrypted on this device before uploading to Google Drive. This key is required to restore your vault if you reinstall the app or switch phones.",
                style = MaterialTheme.typography.bodyMedium,
                color = glass.onGlassSecondary
            )
            Spacer(Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(glass.chipFill)
                    .border(1.dp, glass.accentGlow.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = recoveryKey,
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 16.sp,
                    color = glass.accentGlow,
                    textAlign = TextAlign.Center,
                    lineHeight = 24.sp
                )
            }
            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(glass.statusWarn.copy(alpha = 0.14f))
                    .border(1.dp, glass.statusWarn.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = glass.statusWarn,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Losing this recovery key may make encrypted Google Drive backups permanently unrecoverable.",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.onGlassPrimary
                )
            }

            Spacer(Modifier.height(18.dp))
            GlassSecondaryButton(
                text = "Copy Recovery Key",
                icon = Icons.Default.ContentCopy,
                onClick = {
                    clipboard.setText(AnnotatedString(recoveryKey))
                    onCopy("Recovery key copied — store it somewhere offline & safe")
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "copy_recovery_key_button"
            )
            Spacer(Modifier.height(10.dp))
            GlassPrimaryButton(
                text = "I Have Saved It — Enter Vault",
                onClick = onContinue,
                modifier = Modifier.fillMaxWidth(),
                testTag = "confirm_recovery_key_button"
            )
            if (onRestoreAfterReinstall != null) {
                Spacer(Modifier.height(6.dp))
                TextButton(
                    onClick = {
                        onContinue()
                        onRestoreAfterReinstall()
                    },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudDownload,
                        contentDescription = null,
                        tint = glass.accentGlow,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Reinstalling? Restore from Google Drive",
                        color = glass.accentGlow,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

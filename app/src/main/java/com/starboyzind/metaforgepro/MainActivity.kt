package com.starboyzind.metaforgepro

import android.app.Activity
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.starboyzind.metaforgepro.config.AppConfig
import com.starboyzind.metaforgepro.ui.StudioViewModel
import com.starboyzind.metaforgepro.ui.WorkspaceTab
import com.starboyzind.metaforgepro.ui.screens.AiLabScreen
import com.starboyzind.metaforgepro.ui.screens.BatchScreen
import com.starboyzind.metaforgepro.ui.screens.GalleryScreen
import com.starboyzind.metaforgepro.ui.screens.InspectorScreen
import com.starboyzind.metaforgepro.ui.screens.OnboardingScreen
import com.starboyzind.metaforgepro.ui.screens.SettingsDialog
import com.starboyzind.metaforgepro.ui.screens.VaultLockScreen
import com.starboyzind.metaforgepro.ui.screens.VaultScreen
import com.starboyzind.metaforgepro.ui.theme.LocalStudioTokens
import com.starboyzind.metaforgepro.ui.theme.MetaForgeStudioTheme

class MainActivity : AppCompatActivity() {

    private val viewModel: StudioViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val onboardingDone by viewModel.onboardingCompleted.collectAsState()
            val themeMode by viewModel.themeMode.collectAsState()
            val languageCode by viewModel.languageCode.collectAsState()
            val flagSecureGlobal by viewModel.flagSecureGlobal.collectAsState()
            val appLockEnabled by viewModel.appLockEnabled.collectAsState()
            val isAppLocked by viewModel.isAppLocked.collectAsState()
            val biometricEnabled by viewModel.biometricEnabled.collectAsState()
            val hasPinConfigured by viewModel.hasPinConfigured.collectAsState()
            val activeTab by viewModel.activeTab.collectAsState()
            val isVaultUnlocked by viewModel.isVaultUnlocked.collectAsState()
            val showWelcomeTour by viewModel.showWelcomeTour.collectAsState()

            // Enforce FLAG_SECURE permanently inside Vault / Lock screens, or globally if toggled
            val shouldBlockScreenshots = flagSecureGlobal || isAppLocked || activeTab == WorkspaceTab.VAULT
            LaunchedEffect(shouldBlockScreenshots) {
                if (shouldBlockScreenshots) {
                    window.setFlags(
                        WindowManager.LayoutParams.FLAG_SECURE,
                        WindowManager.LayoutParams.FLAG_SECURE
                    )
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            LaunchedEffect(onboardingDone) {
                if (onboardingDone) {
                    viewModel.refreshGallery()
                }
            }

            MetaForgeStudioTheme(mode = themeMode) {
                when {
                    !onboardingDone || showWelcomeTour -> {
                        OnboardingScreen(
                            currentTheme = themeMode,
                            currentLang = languageCode,
                            onSelectTheme = viewModel::setThemeMode,
                            onSelectLang = viewModel::setLanguage,
                            onSavePin = viewModel::savePin,
                            onToggleBiometric = viewModel::setBiometricEnabled,
                            onComplete = {
                                viewModel.setShowWelcomeTour(false)
                                viewModel.completeOnboarding()
                            }
                        )
                    }
                    isAppLocked -> {
                        VaultLockScreen(
                            biometricEnabled = biometricEnabled,
                            hasPinConfigured = hasPinConfigured,
                            onRequestBiometric = { launchBiometricPrompt { viewModel.onBiometricSuccess() } },
                            onVerifyPin = viewModel::verifyPin
                        )
                    }
                    else -> {
                        MainStudioShell(
                            viewModel = viewModel,
                            onRequestBiometric = { launchBiometricPrompt { viewModel.onBiometricSuccess() } }
                        )
                    }
                }
            }
        }
    }

    private fun launchBiometricPrompt(onSuccess: () -> Unit) {
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(AppConfig.APP_NAME)
            .setSubtitle("Authenticate to unlock Encrypted Vault")
            .setNegativeButtonText("Use PIN")
            .build()
        prompt.authenticate(info)
    }
}

@Composable
private fun MainStudioShell(
    viewModel: StudioViewModel,
    onRequestBiometric: () -> Unit
) {
    val tokens = LocalStudioTokens.current
    val activeTab by viewModel.activeTab.collectAsState()
    val photos by viewModel.filteredPhotos.collectAsState()
    val isLoadingGallery by viewModel.isLoadingGallery.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val activeFilter by viewModel.activeFilter.collectAsState()
    val folders by viewModel.folders.collectAsState()
    val selectedFolder by viewModel.selectedFolder.collectAsState()

    val selectedPhoto by viewModel.selectedPhoto.collectAsState()
    val inspection by viewModel.inspection.collectAsState()
    val isInspecting by viewModel.isInspecting.collectAsState()
    val editedMetadata by viewModel.editedMetadata.collectAsState()
    val diffs by viewModel.currentDiffs.collectAsState()
    val presets by viewModel.presets.collectAsState()

    val batchSelectedIds by viewModel.batchSelectedIds.collectAsState()
    val vaultItems by viewModel.vaultItems.collectAsState()
    val isVaultUnlocked by viewModel.isVaultUnlocked.collectAsState()
    val biometricEnabled by viewModel.biometricEnabled.collectAsState()
    val hasPinConfigured by viewModel.hasPinConfigured.collectAsState()

    val themeMode by viewModel.themeMode.collectAsState()
    val languageCode by viewModel.languageCode.collectAsState()
    val flagSecureGlobal by viewModel.flagSecureGlobal.collectAsState()
    val appLockEnabled by viewModel.appLockEnabled.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()

    var showSettings by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    val writeRequestLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            viewModel.confirmOverwriteAfterGrant()
        }
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatus()
        }
    }

    Scaffold(
        containerColor = tokens.bgDeep,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(tokens.bgDeep)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(tokens.accentCyan)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = AppConfig.APP_NAME,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = tokens.textPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.photos_count, photos.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textMuted
                    )
                }
                IconButton(onClick = { showSettings = true }) {
                    Icon(Icons.Outlined.Settings, contentDescription = null, tint = tokens.accentCyan)
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AnimatedContent(targetState = activeTab, label = "workspace_tab") { tab ->
                when (tab) {
                    WorkspaceTab.GALLERY -> GalleryScreen(
                        photos = photos,
                        isLoading = isLoadingGallery,
                        searchQuery = searchQuery,
                        activeFilter = activeFilter,
                        folders = folders,
                        selectedFolder = selectedFolder,
                        onSearchChange = viewModel::updateSearch,
                        onFilterChange = viewModel::updateFilter,
                        onFolderChange = viewModel::updateFolder,
                        onRefresh = viewModel::refreshGallery,
                        onPhotoClick = { viewModel.openInInspector(it, WorkspaceTab.INSPECTOR) }
                    )
                    WorkspaceTab.INSPECTOR -> InspectorScreen(
                        photo = selectedPhoto,
                        inspection = inspection,
                        isInspecting = isInspecting,
                        edited = editedMetadata,
                        diffs = diffs,
                        presets = presets,
                        onEditChange = viewModel::updateEditedMetadata,
                        onReverseGeocode = viewModel::reverseGeocodeCurrent,
                        onRandomizeGps = viewModel::randomizeGps,
                        onEraseGps = viewModel::eraseGps,
                        onSavePreset = viewModel::savePreset,
                        onApplyPreset = viewModel::applyPreset,
                        onSaveAsCopy = viewModel::saveEditedAsNewCopy,
                        onOverwriteOriginal = {
                            viewModel.prepareOverwriteOriginal { sender ->
                                writeRequestLauncher.launch(IntentSenderRequest.Builder(sender).build())
                            }
                        },
                        onMoveToVault = viewModel::movePhotoToVault
                    )
                    WorkspaceTab.AI_LAB -> AiLabScreen(
                        inspection = inspection,
                        onStripAiOnly = viewModel::stripAiTagsOnlyAndExport,
                        onNuclearScrub = viewModel::nuclearScrubAndExport
                    )
                    WorkspaceTab.BATCH -> BatchScreen(
                        photos = photos,
                        selectedIds = batchSelectedIds,
                        onToggleSelect = viewModel::toggleBatchSelect,
                        onSelectAll = viewModel::selectAllBatch,
                        onClear = viewModel::clearBatchSelection,
                        onStampCopyright = viewModel::batchStampCopyright,
                        onTimeShift = viewModel::batchTimeShift,
                        onBulkScrub = viewModel::batchNuclearScrub
                    )
                    WorkspaceTab.VAULT -> {
                        if (!isVaultUnlocked) {
                            VaultLockScreen(
                                biometricEnabled = biometricEnabled,
                                hasPinConfigured = hasPinConfigured,
                                onRequestBiometric = onRequestBiometric,
                                onVerifyPin = viewModel::verifyPin
                            )
                        } else {
                            VaultScreen(
                                items = vaultItems,
                                loadThumb = viewModel::loadVaultThumbnail,
                                loadFull = viewModel::loadVaultFullImage,
                                decryptName = viewModel::decryptVaultItemName,
                                onExportItem = viewModel::exportVaultItem,
                                onDeleteItem = viewModel::deleteVaultItem,
                                onLockNow = viewModel::lockVault
                            )
                        }
                    }
                }
            }

            // Floating Obsidian Pro Studio Navigation Dock
            StudioDockBar(
                activeTab = activeTab,
                onSelectTab = viewModel::setTab,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }
    }

    if (showSettings) {
        SettingsDialog(
            themeMode = themeMode,
            languageCode = languageCode,
            flagSecureGlobal = flagSecureGlobal,
            appLockEnabled = appLockEnabled,
            biometricEnabled = biometricEnabled,
            onSelectTheme = viewModel::setThemeMode,
            onSelectLang = viewModel::setLanguage,
            onToggleFlagSecure = viewModel::setFlagSecureGlobal,
            onToggleAppLock = viewModel::setAppLockEnabled,
            onToggleBiometric = viewModel::setBiometricEnabled,
            onSaveNewPin = viewModel::savePin,
            onOpenWelcomeTour = { viewModel.setShowWelcomeTour(true) },
            onDismiss = { showSettings = false }
        )
    }
}

@Composable
private fun StudioDockBar(
    activeTab: WorkspaceTab,
    onSelectTab: (WorkspaceTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalStudioTokens.current
    val items = listOf(
        Triple(WorkspaceTab.GALLERY, Icons.Outlined.PhotoLibrary, stringResource(R.string.nav_gallery)),
        Triple(WorkspaceTab.INSPECTOR, Icons.Outlined.Science, stringResource(R.string.nav_inspector)),
        Triple(WorkspaceTab.AI_LAB, Icons.Outlined.AutoAwesome, stringResource(R.string.nav_ai_lab)),
        Triple(WorkspaceTab.BATCH, Icons.Outlined.Layers, stringResource(R.string.nav_batch)),
        Triple(WorkspaceTab.VAULT, Icons.Outlined.Lock, stringResource(R.string.nav_vault))
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(tokens.surfacePanel.copy(alpha = 0.96f))
            .border(1.dp, tokens.borderHairline, RoundedCornerShape(20.dp))
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { (tab, icon, label) ->
            val selected = activeTab == tab
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) tokens.accentCyan.copy(alpha = 0.14f) else tokens.surfacePanel.copy(alpha = 0f))
                    .clickable { onSelectTab(tab) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (selected) tokens.accentCyan else tokens.textMuted,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = label,
                    color = if (selected) tokens.accentCyan else tokens.textMuted,
                    fontSize = 10.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}

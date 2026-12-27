package com.starboyzind.metaforgepro.ui

import android.app.Application
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.starboyzind.metaforgepro.MetaForgeApp
import com.starboyzind.metaforgepro.data.MediaRepository
import com.starboyzind.metaforgepro.data.PresetCodec
import com.starboyzind.metaforgepro.data.db.EditHistoryEntity
import com.starboyzind.metaforgepro.data.db.MetadataPresetEntity
import com.starboyzind.metaforgepro.data.db.VaultItemEntity
import com.starboyzind.metaforgepro.metadata.BinaryMetadataParser
import com.starboyzind.metaforgepro.metadata.EditableMetadata
import com.starboyzind.metaforgepro.metadata.FullPhotoInspection
import com.starboyzind.metaforgepro.metadata.GalleryFilter
import com.starboyzind.metaforgepro.metadata.GalleryPhoto
import com.starboyzind.metaforgepro.metadata.MetadataDiffItem
import com.starboyzind.metaforgepro.metadata.MetadataEngine
import com.starboyzind.metaforgepro.security.AppPreferences
import com.starboyzind.metaforgepro.security.KeystoreCryptoManager
import com.starboyzind.metaforgepro.security.StudioThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class WorkspaceTab {
    GALLERY, INSPECTOR, AI_LAB, BATCH, VAULT
}

data class DecryptedPreset(
    val entity: MetadataPresetEntity,
    val metadata: EditableMetadata
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as MetaForgeApp
    private val prefs = app.preferences
    private val db = app.database
    private val vaultStorage = app.vaultStorage
    private val repo = MediaRepository(application)

    private val _onboardingCompleted = MutableStateFlow(prefs.onboardingCompleted)
    val onboardingCompleted: StateFlow<Boolean> = _onboardingCompleted.asStateFlow()

    private val _themeMode = MutableStateFlow(prefs.themeMode)
    val themeMode: StateFlow<StudioThemeMode> = _themeMode.asStateFlow()

    private val _languageCode = MutableStateFlow(prefs.languageCode)
    val languageCode: StateFlow<String> = _languageCode.asStateFlow()

    private val _flagSecureGlobal = MutableStateFlow(prefs.flagSecureGlobal)
    val flagSecureGlobal: StateFlow<Boolean> = _flagSecureGlobal.asStateFlow()

    private val _appLockEnabled = MutableStateFlow(prefs.appLockEnabled)
    val appLockEnabled: StateFlow<Boolean> = _appLockEnabled.asStateFlow()

    private val _biometricEnabled = MutableStateFlow(prefs.biometricEnabled)
    val biometricEnabled: StateFlow<Boolean> = _biometricEnabled.asStateFlow()

    private val _hasPinConfigured = MutableStateFlow(prefs.hasPinConfigured())
    val hasPinConfigured: StateFlow<Boolean> = _hasPinConfigured.asStateFlow()

    private val _isVaultUnlocked = MutableStateFlow(!prefs.hasPinConfigured() && !prefs.biometricEnabled)
    val isVaultUnlocked: StateFlow<Boolean> = _isVaultUnlocked.asStateFlow()

    private val _isAppLocked = MutableStateFlow(prefs.appLockEnabled && (prefs.hasPinConfigured() || prefs.biometricEnabled))
    val isAppLocked: StateFlow<Boolean> = _isAppLocked.asStateFlow()

    private val _activeTab = MutableStateFlow(WorkspaceTab.GALLERY)
    val activeTab: StateFlow<WorkspaceTab> = _activeTab.asStateFlow()

    private val _allPhotos = MutableStateFlow<List<GalleryPhoto>>(emptyList())
    private val _isLoadingGallery = MutableStateFlow(false)
    val isLoadingGallery: StateFlow<Boolean> = _isLoadingGallery.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _activeFilter = MutableStateFlow(GalleryFilter.ALL)
    val activeFilter: StateFlow<GalleryFilter> = _activeFilter.asStateFlow()

    private val _selectedFolder = MutableStateFlow<String?>(null)
    val selectedFolder: StateFlow<String?> = _selectedFolder.asStateFlow()

    val folders: StateFlow<List<String>> = _allPhotos
        .combine(_selectedFolder) { photos, _ ->
            photos.map { it.folderName }.distinct().sorted()
        }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val _showWelcomeTour = MutableStateFlow(false)
    val showWelcomeTour: StateFlow<Boolean> = _showWelcomeTour.asStateFlow()

    fun setShowWelcomeTour(show: Boolean) { _showWelcomeTour.value = show }

    val filteredPhotos: StateFlow<List<GalleryPhoto>> = combine(
        _allPhotos, _searchQuery, _activeFilter, _selectedFolder
    ) { photos, query, filter, folder ->
        photos.filter { p ->
            val matchesFilter = when (filter) {
                GalleryFilter.ALL -> true
                GalleryFilter.PHOTOS -> p.mediaType == com.starboyzind.metaforgepro.metadata.MediaType.PHOTO
                GalleryFilter.VIDEOS -> p.mediaType == com.starboyzind.metaforgepro.metadata.MediaType.VIDEO
                GalleryFilter.EDITED -> p.isEdited
                GalleryFilter.HAS_GPS -> p.hasGps
                GalleryFilter.HAS_AI_TAGS -> p.hasAiTags
                GalleryFilter.JPG -> p.mimeType.contains("jpeg", true) || p.mimeType.contains("jpg", true)
                GalleryFilter.PNG -> p.mimeType.contains("png", true)
                GalleryFilter.WEBP -> p.mimeType.contains("webp", true)
                GalleryFilter.RAW -> p.mimeType.contains("dng", true) || p.mimeType.contains("raw", true) || p.displayName.endsWith(".dng", true)
                GalleryFilter.HEAVY_META -> p.isHeavyMetadata
            }
            val matchesFolder = folder == null || p.folderName == folder
            val q = query.trim()
            val matchesQuery = q.isEmpty() ||
                p.displayName.contains(q, ignoreCase = true) ||
                p.cameraModel.contains(q, ignoreCase = true) ||
                p.folderName.contains(q, ignoreCase = true) ||
                p.editToolSummary.contains(q, ignoreCase = true)
            matchesFilter && matchesFolder && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    // Inspector & Editor state
    private val _selectedPhoto = MutableStateFlow<GalleryPhoto?>(null)
    val selectedPhoto: StateFlow<GalleryPhoto?> = _selectedPhoto.asStateFlow()

    private val _inspection = MutableStateFlow<FullPhotoInspection?>(null)
    val inspection: StateFlow<FullPhotoInspection?> = _inspection.asStateFlow()

    private val _isInspecting = MutableStateFlow(false)
    val isInspecting: StateFlow<Boolean> = _isInspecting.asStateFlow()

    private val _editedMetadata = MutableStateFlow(EditableMetadata())
    val editedMetadata: StateFlow<EditableMetadata> = _editedMetadata.asStateFlow()

    val currentDiffs: StateFlow<List<MetadataDiffItem>> = combine(_inspection, _editedMetadata) { insp, edited ->
        if (insp == null) emptyList() else MetadataEngine.computeDiff(insp.original, edited)
    }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    // Batch Studio selection
    private val _batchSelectedIds = MutableStateFlow<Set<Long>>(emptySet())
    val batchSelectedIds: StateFlow<Set<Long>> = _batchSelectedIds.asStateFlow()

    // Presets & Vault from Room
    val presets: StateFlow<List<DecryptedPreset>> = db.presetDao().observeAll()
        .combine(_themeMode) { list, _ ->
            list.mapNotNull { entity ->
                runCatching {
                    val json = KeystoreCryptoManager.decryptString(entity.encryptedPayloadJson)
                    DecryptedPreset(entity, PresetCodec.fromJson(json))
                }.getOrNull()
            }
        }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val vaultItems: StateFlow<List<VaultItemEntity>> = db.vaultDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    // Pending Scoped Storage write request
    private var pendingOverwriteBytes: ByteArray? = null
    private var pendingOverwriteUri: Uri? = null

    fun clearStatus() { _statusMessage.value = null }

    fun setTab(tab: WorkspaceTab) { _activeTab.value = tab }

    fun setThemeMode(mode: StudioThemeMode) {
        prefs.themeMode = mode
        _themeMode.value = mode
    }

    fun setLanguage(code: String) {
        prefs.languageCode = code
        _languageCode.value = code
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(code))
    }

    fun setFlagSecureGlobal(enabled: Boolean) {
        prefs.flagSecureGlobal = enabled
        _flagSecureGlobal.value = enabled
    }

    fun setAppLockEnabled(enabled: Boolean) {
        prefs.appLockEnabled = enabled
        _appLockEnabled.value = enabled
    }

    fun setBiometricEnabled(enabled: Boolean) {
        prefs.biometricEnabled = enabled
        _biometricEnabled.value = enabled
    }

    fun savePin(pin: String) {
        prefs.savePin(pin)
        _hasPinConfigured.value = true
    }

    fun verifyPin(pin: String): AppPreferences.PinVerifyResult {
        val res = prefs.verifyPinWithCooldown(pin)
        if (res is AppPreferences.PinVerifyResult.Success) {
            _isVaultUnlocked.value = true
            _isAppLocked.value = false
        }
        return res
    }

    fun onBiometricSuccess() {
        _isVaultUnlocked.value = true
        _isAppLocked.value = false
    }

    fun lockVault() {
        if (prefs.hasPinConfigured() || prefs.biometricEnabled) {
            _isVaultUnlocked.value = false
        }
    }

    fun completeOnboarding() {
        prefs.termsAccepted = true
        prefs.onboardingCompleted = true
        _onboardingCompleted.value = true
        refreshGallery()
    }

    fun refreshGallery() {
        viewModelScope.launch {
            _isLoadingGallery.value = true
            _allPhotos.value = repo.loadGalleryPhotos()
            _isLoadingGallery.value = false
        }
    }

    fun updateSearch(q: String) { _searchQuery.value = q }
    fun updateFilter(f: GalleryFilter) { _activeFilter.value = f }
    fun updateFolder(folder: String?) { _selectedFolder.value = folder }

    fun openInInspector(photo: GalleryPhoto, switchToTab: WorkspaceTab = WorkspaceTab.INSPECTOR) {
        _selectedPhoto.value = photo
        _activeTab.value = switchToTab
        viewModelScope.launch {
            _isInspecting.value = true
            val insp = MetadataEngine.inspectPhoto(app, photo)
            _inspection.value = insp
            if (insp != null) {
                _editedMetadata.value = insp.original
            }
            _isInspecting.value = false
        }
    }

    fun updateEditedMetadata(transform: (EditableMetadata) -> EditableMetadata) {
        _editedMetadata.value = transform(_editedMetadata.value)
    }

    fun reverseGeocodeCurrent() {
        val lat = _editedMetadata.value.latitude.toDoubleOrNull()
        val lon = _editedMetadata.value.longitude.toDoubleOrNull()
        if (lat == null || lon == null) {
            _statusMessage.value = "Enter valid numeric Latitude & Longitude first."
            return
        }
        viewModelScope.launch {
            val place = MetadataEngine.reverseGeocode(app, lat, lon)
            _editedMetadata.value = _editedMetadata.value.copy(resolvedPlaceName = place)
        }
    }

    fun randomizeGps() {
        val (lat, lon) = MetadataEngine.randomGpsPair()
        _editedMetadata.value = _editedMetadata.value.copy(
            latitude = lat,
            longitude = lon,
            resolvedPlaceName = ""
        )
    }

    fun eraseGps() {
        _editedMetadata.value = _editedMetadata.value.copy(
            latitude = "",
            longitude = "",
            altitude = "",
            gpsTimestamp = "",
            resolvedPlaceName = ""
        )
    }

    fun savePreset(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val json = PresetCodec.toJson(_editedMetadata.value)
            val enc = KeystoreCryptoManager.encryptString(json)
            db.presetDao().insert(MetadataPresetEntity(name = name.trim(), encryptedPayloadJson = enc))
            _statusMessage.value = "Preset '$name' saved securely."
        }
    }

    fun applyPreset(preset: DecryptedPreset) {
        _editedMetadata.value = PresetCodec.applyPresetOverlay(_editedMetadata.value, preset.metadata)
        _statusMessage.value = "Applied preset '${preset.entity.name}'."
    }

    fun deletePreset(preset: DecryptedPreset) {
        viewModelScope.launch(Dispatchers.IO) {
            db.presetDao().delete(preset.entity)
        }
    }

    fun saveEditedAsNewCopy() {
        val photo = _selectedPhoto.value ?: return
        viewModelScope.launch {
            val srcBytes = withContext(Dispatchers.IO) {
                MetadataEngine.readOriginalBytes(app, photo.uri)
            } ?: return@launch
            val ext = photo.displayName.substringAfterLast('.', "jpg")
            val newBytes = withContext(Dispatchers.IO) {
                MetadataEngine.applyMetadataToBytes(app, srcBytes, _editedMetadata.value, ext)
            }
            val newUri = repo.saveAsNewCopy(photo.displayName, photo.mimeType, newBytes)
            if (newUri != null) {
                recordEditHistory(photo, "Saved copy with ${currentDiffs.value.size} changes")
                _statusMessage.value = "Saved new copy to Pictures/MetaForgePro"
                refreshGallery()
            } else {
                _statusMessage.value = "Failed to save copy."
            }
        }
    }

    fun prepareOverwriteOriginal(onIntentSenderReady: (IntentSender) -> Unit) {
        val photo = _selectedPhoto.value ?: return
        viewModelScope.launch {
            val srcBytes = withContext(Dispatchers.IO) {
                MetadataEngine.readOriginalBytes(app, photo.uri)
            } ?: return@launch
            val ext = photo.displayName.substringAfterLast('.', "jpg")
            val newBytes = withContext(Dispatchers.IO) {
                MetadataEngine.applyMetadataToBytes(app, srcBytes, _editedMetadata.value, ext)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pendingOverwriteBytes = newBytes
                pendingOverwriteUri = photo.uri
                val pi = MediaStore.createWriteRequest(app.contentResolver, listOf(photo.uri))
                onIntentSenderReady(pi.intentSender)
            } else {
                val ok = repo.overwriteUri(photo.uri, newBytes)
                _statusMessage.value = if (ok) "Original updated." else "Overwrite failed."
                if (ok) openInInspector(photo)
            }
        }
    }

    fun confirmOverwriteAfterGrant() {
        val bytes = pendingOverwriteBytes ?: return
        val uri = pendingOverwriteUri ?: return
        pendingOverwriteBytes = null
        pendingOverwriteUri = null
        viewModelScope.launch {
            val ok = repo.overwriteUri(uri, bytes)
            _statusMessage.value = if (ok) "Original file overwritten safely." else "Overwrite failed."
            _selectedPhoto.value?.let { openInInspector(it) }
        }
    }

    // AI Lab actions
    fun stripAiTagsOnlyAndExport() {
        val photo = _selectedPhoto.value ?: return
        viewModelScope.launch {
            val src = withContext(Dispatchers.IO) { MetadataEngine.readOriginalBytes(app, photo.uri) } ?: return@launch
            val stripped = withContext(Dispatchers.IO) { BinaryMetadataParser.stripAiAndSoftwareChunksOnly(src) }
            val uri = repo.saveAsNewCopy(photo.displayName.replace(".", "_noai."), photo.mimeType, stripped)
            _statusMessage.value = if (uri != null) "AI & C2PA tags stripped; camera EXIF preserved." else "Export failed."
            refreshGallery()
        }
    }

    fun nuclearScrubAndExport(quality: Int) {
        val photo = _selectedPhoto.value ?: return
        viewModelScope.launch {
            val src = withContext(Dispatchers.IO) { MetadataEngine.readOriginalBytes(app, photo.uri) } ?: return@launch
            val clean = withContext(Dispatchers.IO) { MetadataEngine.nuclearPrivacyScrub(src, photo.mimeType, quality) }
            val uri = repo.saveAsNewCopy(photo.displayName.replace(".", "_clean."), photo.mimeType, clean)
            _statusMessage.value = if (uri != null) "Nuclear scrub complete (100% metadata-free)." else "Export failed."
            refreshGallery()
        }
    }

    // Batch Studio
    fun toggleBatchSelect(id: Long) {
        _batchSelectedIds.value = _batchSelectedIds.value.let { set ->
            if (id in set) set - id else set + id
        }
    }

    fun selectAllBatch() {
        _batchSelectedIds.value = filteredPhotos.value.map { it.id }.toSet()
    }

    fun clearBatchSelection() {
        _batchSelectedIds.value = emptySet()
    }

    fun batchStampCopyright(artist: String, copyright: String) {
        val ids = _batchSelectedIds.value
        val targets = _allPhotos.value.filter { it.id in ids }
        if (targets.isEmpty()) return
        viewModelScope.launch {
            var done = 0
            withContext(Dispatchers.IO) {
                for (p in targets) {
                    val bytes = MetadataEngine.readOriginalBytes(app, p.uri) ?: continue
                    val insp = MetadataEngine.inspectBytes(p, bytes)
                    val updated = insp.original.copy(
                        artist = artist.ifBlank { insp.original.artist },
                        copyright = copyright.ifBlank { insp.original.copyright }
                    )
                    val ext = p.displayName.substringAfterLast('.', "jpg")
                    val out = MetadataEngine.applyMetadataToBytes(app, bytes, updated, ext)
                    if (repo.saveAsNewCopy(p.displayName, p.mimeType, out) != null) done++
                }
            }
            _statusMessage.value = "Stamped copyright on $done/${targets.size} photos."
            clearBatchSelection()
            refreshGallery()
        }
    }

    fun batchTimeShift(deltaHours: Int) {
        val ids = _batchSelectedIds.value
        val targets = _allPhotos.value.filter { it.id in ids }
        if (targets.isEmpty()) return
        viewModelScope.launch {
            var done = 0
            withContext(Dispatchers.IO) {
                for (p in targets) {
                    val bytes = MetadataEngine.readOriginalBytes(app, p.uri) ?: continue
                    val insp = MetadataEngine.inspectBytes(p, bytes)
                    val shifted = MetadataEngine.shiftExifDateTime(insp.original.dateTimeOriginal, deltaHours)
                    val updated = insp.original.copy(dateTimeOriginal = shifted, dateTimeDigitized = shifted)
                    val ext = p.displayName.substringAfterLast('.', "jpg")
                    val out = MetadataEngine.applyMetadataToBytes(app, bytes, updated, ext)
                    if (repo.saveAsNewCopy(p.displayName, p.mimeType, out) != null) done++
                }
            }
            _statusMessage.value = "Shifted timestamps by ${deltaHours}h on $done photos."
            clearBatchSelection()
            refreshGallery()
        }
    }

    fun batchNuclearScrub() {
        val ids = _batchSelectedIds.value
        val targets = _allPhotos.value.filter { it.id in ids }
        if (targets.isEmpty()) return
        viewModelScope.launch {
            var done = 0
            withContext(Dispatchers.IO) {
                for (p in targets) {
                    val bytes = MetadataEngine.readOriginalBytes(app, p.uri) ?: continue
                    val clean = MetadataEngine.nuclearPrivacyScrub(bytes, p.mimeType, 96)
                    if (repo.saveAsNewCopy(p.displayName.replace(".", "_clean."), p.mimeType, clean) != null) done++
                }
            }
            _statusMessage.value = "Privacy-scrubbed $done/${targets.size} photos."
            clearBatchSelection()
            refreshGallery()
        }
    }

    // Vault operations
    fun movePhotoToVault(photo: GalleryPhoto) {
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.IO) { MetadataEngine.readOriginalBytes(app, photo.uri) } ?: return@launch
            vaultStorage.importBytesToVault(bytes, photo.displayName, photo.mimeType)
            _statusMessage.value = "Encrypted & added '${photo.displayName}' to Private Vault."
        }
    }

    suspend fun loadVaultThumbnail(item: VaultItemEntity): ByteArray? =
        vaultStorage.decryptThumbnail(item)

    suspend fun loadVaultFullImage(item: VaultItemEntity): ByteArray? =
        vaultStorage.decryptFullImage(item)

    fun decryptVaultItemName(item: VaultItemEntity): String =
        vaultStorage.decryptName(item)

    fun exportVaultItem(item: VaultItemEntity) {
        viewModelScope.launch {
            val bytes = vaultStorage.decryptFullImage(item) ?: return@launch
            val name = vaultStorage.decryptName(item)
            val uri = repo.saveAsNewCopy(name, item.mimeType, bytes)
            _statusMessage.value = if (uri != null) "Exported decrypted copy to Pictures/MetaForgePro." else "Export failed."
            refreshGallery()
        }
    }

    fun deleteVaultItem(item: VaultItemEntity) {
        viewModelScope.launch {
            vaultStorage.deleteVaultItem(item)
            _statusMessage.value = "Permanently deleted from Vault."
        }
    }

    private suspend fun recordEditHistory(photo: GalleryPhoto, summary: String) {
        withContext(Dispatchers.IO) {
            val enc = KeystoreCryptoManager.encryptString(summary)
            db.editHistoryDao().insert(
                EditHistoryEntity(
                    mediaUri = photo.uri.toString(),
                    fileName = photo.displayName,
                    encryptedDiffSummary = enc
                )
            )
        }
    }
}

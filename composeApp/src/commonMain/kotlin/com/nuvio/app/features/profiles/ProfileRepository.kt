package com.nuvio.app.features.profiles

import co.touchlab.kermit.Logger
import com.nuvio.app.core.auth.AuthRepository
import com.nuvio.app.core.auth.AuthState
import com.nuvio.app.core.auth.CineAuthClient
import com.nuvio.app.core.auth.isAnonymous
import com.nuvio.app.core.network.ServerConfigurationRepository
import com.nuvio.app.core.network.SupabaseProvider
import com.nuvio.app.core.poster.CustomPosterUrlRepository
import com.nuvio.app.core.auth.CineSessionPersistence
import com.nuvio.app.core.sync.ProfileSettingsSync
import com.nuvio.app.core.sync.putSyncOriginClientId
import com.nuvio.app.core.tracking.ensureTrackingProvidersRegistered
import com.nuvio.app.features.addons.AddonRepository
import com.nuvio.app.features.collection.CollectionMobileSettingsRepository
import com.nuvio.app.features.collection.CollectionRepository
import com.nuvio.app.features.downloads.DownloadsRepository
import com.nuvio.app.features.details.MetaScreenSettingsRepository
import com.nuvio.app.features.home.HomeCatalogSettingsRepository
import com.nuvio.app.features.home.HomeRepository
import com.nuvio.app.core.ui.CardDepthStyleRepository
import com.nuvio.app.core.ui.PosterCardStyleRepository
import com.nuvio.app.features.library.LibraryRepository
import com.nuvio.app.features.library.LibraryDisplaySettingsRepository
import com.nuvio.app.features.mdblist.MdbListSettingsRepository
import com.nuvio.app.features.notifications.EpisodeReleaseNotificationsRepository
import com.nuvio.app.features.p2p.P2pSettingsRepository
import com.nuvio.app.features.player.PlayerSettingsRepository
import com.nuvio.app.features.plugins.PluginRepository
import com.nuvio.app.features.search.SearchHistoryRepository
import com.nuvio.app.features.search.SearchRepository
import com.nuvio.app.features.servers.ServerRepository
import com.nuvio.app.features.settings.ThemeSettingsRepository
import com.nuvio.app.features.streams.StreamBadgeSettingsRepository
import com.nuvio.app.features.tracking.TrackingProviderRegistry
import com.nuvio.app.features.tracking.TrackingSettingsRepository
import com.nuvio.app.features.tmdb.TmdbSettingsRepository
import com.nuvio.app.features.watched.WatchedRepository
import com.nuvio.app.features.watchprogress.ContinueWatchingPreferencesRepository
import com.nuvio.app.features.watchprogress.WatchProgressRepository
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.put
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

@Serializable
private data class StoredProfilePayload(
    val userId: String,
    val activeProfileIndex: Int = 1,
    val hasEverSelectedProfile: Boolean = false,
    val rememberLastProfileEnabled: Boolean = false,
    val profiles: List<NuvioProfile> = emptyList(),
)

object ProfileRepository {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val log = Logger.withTag("ProfileRepository")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private fun localizedString(resource: StringResource): String = runBlocking { getString(resource) }

    private val _state = MutableStateFlow(ProfileState())
    val state: StateFlow<ProfileState> = _state.asStateFlow()

    private var activeProfileIndex: Int = 1
    private var loadedCacheForUserId: String? = null

    val activeProfileId: Int get() = activeProfileIndex

    fun setRememberLastProfileEnabled(enabled: Boolean) {
        if (_state.value.rememberLastProfileEnabled == enabled) return

        _state.value = _state.value.copy(rememberLastProfileEnabled = enabled)
        persist()
    }

    fun loadCachedProfiles(): Boolean {
        val stored = decodeStoredPayload() ?: return false
        loadedCacheForUserId = stored.userId
        applyStoredPayload(stored)
        ThemeSettingsRepository.onProfileChanged()
        return _state.value.profiles.isNotEmpty()
    }

    fun ensureLoaded(userId: String) {
        if (loadedCacheForUserId == userId && _state.value.isLoaded) return

        val stored = decodeStoredPayload()
        loadedCacheForUserId = userId
        if (stored == null) {
            _state.value = ProfileState()
            activeProfileIndex = 1
            return
        }

        if (stored.userId != userId) {
            _state.value = ProfileState()
            activeProfileIndex = 1
            return
        }

        applyStoredPayload(stored)
    }

    fun clearInMemory() {
        loadedCacheForUserId = null
        activeProfileIndex = 1
        _state.value = ProfileState()
    }

    private fun buildDefaultHostProfile(authState: AuthState.Authenticated): NuvioProfile {
        val emailPrefix = authState.email
            ?.substringBefore('@')
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.replaceFirstChar { it.uppercase() }
            ?.take(18)
        return NuvioProfile(
            id = "host_${authState.userId.take(12)}",
            userId = authState.userId,
            profileIndex = 1,
            name = emailPrefix ?: "Principal",
            avatarColorHex = PROFILE_COLORS.first(),
        )
    }

    private suspend fun fetchCloudMetadataProfiles(): Pair<Boolean, List<NuvioProfile>> {
        var token = AuthRepository.currentAccessToken()
            ?: AuthRepository.refreshAccessToken()
            ?: return false to emptyList()

        var userRes = CineAuthClient.fetchSupabaseUser(token)
        if (userRes.isFailure) {
            val refreshed = AuthRepository.refreshAccessToken()
            if (!refreshed.isNullOrBlank() && refreshed != token) {
                token = refreshed
                userRes = CineAuthClient.fetchSupabaseUser(token)
            }
        }
        val user = userRes.getOrNull() ?: return false to emptyList()
        val rawArray = user.user_metadata?.get("cine_profiles") as? JsonArray ?: return true to emptyList()
        val decoded = rawArray.mapNotNull { element ->
            runCatching { json.decodeFromJsonElement<NuvioProfile>(element) }.getOrNull()
        }.map { p ->
            p.copy(userId = user.id.ifBlank { p.userId })
        }.sortedBy { it.profileIndex }
        return true to decoded
    }

    private suspend fun saveCloudMetadataProfiles(profiles: List<NuvioProfile>) {
        var token = AuthRepository.currentAccessToken()
            ?: AuthRepository.refreshAccessToken()
            ?: return

        val encodedArray = json.encodeToJsonElement(profiles).jsonArray
        var saveRes = CineAuthClient.saveSupabaseProfilesMetadata(token, encodedArray)
        if (saveRes.isFailure) {
            val refreshed = AuthRepository.refreshAccessToken()
            if (!refreshed.isNullOrBlank() && refreshed != token) {
                token = refreshed
                saveRes = CineAuthClient.saveSupabaseProfilesMetadata(token, encodedArray)
            }
        }
        saveRes.onFailure { e ->
            log.w(e) { "Failed to sync profiles to cloud metadata; preserved locally" }
        }
    }

    suspend fun pullProfiles() {
        val authState = AuthRepository.state.value
        if (authState.isAnonymous || authState !is AuthState.Authenticated) {
            if (!_state.value.isLoaded) {
                _state.value = _state.value.copy(isLoaded = true)
            }
            return
        }

        if (ServerConfigurationRepository.active.value.isCustom) {
            try {
                val result = SupabaseProvider.client.postgrest.rpc("sync_pull_profiles")
                val profiles = result.decodeList<NuvioProfile>().sortedBy { it.profileIndex }
                _state.value = _state.value.copy(
                    profiles = profiles,
                    isLoaded = true,
                    activeProfile = profiles.find { it.profileIndex == activeProfileIndex }
                        ?: profiles.firstOrNull(),
                )
                if (_state.value.activeProfile != null) {
                    activeProfileIndex = _state.value.activeProfile!!.profileIndex
                }
                persist()
            } catch (e: Throwable) {
                if (AuthRepository.signOutIfSessionInvalid(e, "Profile pull")) return
                log.e(e) { "Failed to pull custom-server profiles" }
                if (!_state.value.isLoaded) {
                    _state.value = _state.value.copy(isLoaded = true)
                }
            }
            return
        }

        val (fetchedOk, cloudProfiles) = fetchCloudMetadataProfiles()
        val resolvedProfiles = when {
            cloudProfiles.isNotEmpty() -> cloudProfiles
            _state.value.profiles.isNotEmpty() -> {
                if (fetchedOk) {
                    saveCloudMetadataProfiles(_state.value.profiles)
                }
                _state.value.profiles
            }
            else -> {
                val hostProfile = buildDefaultHostProfile(authState)
                listOf(hostProfile).also { initial ->
                    saveCloudMetadataProfiles(initial)
                }
            }
        }.sortedBy { it.profileIndex }

        _state.value = _state.value.copy(
            profiles = resolvedProfiles,
            isLoaded = true,
            activeProfile = resolvedProfiles.find { it.profileIndex == activeProfileIndex }
                ?: resolvedProfiles.firstOrNull(),
        )
        _state.value.activeProfile?.let { activeProfileIndex = it.profileIndex }
        syncPinCache(resolvedProfiles)
        persist()
    }

    fun selectProfile(profileIndex: Int) {
        activeProfileIndex = profileIndex
        CustomPosterUrlRepository.onProfileChanged()
        val selectedProfile = _state.value.profiles.find { it.profileIndex == profileIndex }
        _state.value = _state.value.copy(
            activeProfile = selectedProfile,
            hasEverSelectedProfile = selectedProfile != null || _state.value.hasEverSelectedProfile,
        )
        persist()
        WatchedRepository.onProfileChanged(profileIndex)
        TrackingSettingsRepository.onProfileChanged()
        ensureTrackingProvidersRegistered()
        TrackingProviderRegistry.onProfileChanged()
        LibraryRepository.onProfileChanged(profileIndex)
        LibraryDisplaySettingsRepository.onProfileChanged()
        WatchProgressRepository.onProfileChanged(profileIndex)
        AddonRepository.onProfileChanged(profileIndex)
        if (com.nuvio.app.core.build.AppFeaturePolicy.pluginsEnabled) {
            PluginRepository.onProfileChanged(profileIndex)
        }
        ThemeSettingsRepository.onProfileChanged()
        PosterCardStyleRepository.onProfileChanged()
        CardDepthStyleRepository.onProfileChanged()
        PlayerSettingsRepository.onProfileChanged()
        StreamBadgeSettingsRepository.onProfileChanged()
        P2pSettingsRepository.onProfileChanged()
        HomeCatalogSettingsRepository.onProfileChanged()
        HomeRepository.clear()
        MetaScreenSettingsRepository.onProfileChanged()
        com.nuvio.app.features.shuffle.EpisodeShuffleRepository.onProfileChanged()
        ContinueWatchingPreferencesRepository.onProfileChanged()
        com.nuvio.app.features.watchprogress.ContinueWatchingEnrichmentCache.onProfileChanged()
        EpisodeReleaseNotificationsRepository.onProfileChanged()
        TmdbSettingsRepository.onProfileChanged()
        MdbListSettingsRepository.onProfileChanged()
        SearchHistoryRepository.onProfileChanged()
        SearchRepository.reset()
        CollectionRepository.onProfileChanged()
        CollectionMobileSettingsRepository.onProfileChanged()
        DownloadsRepository.onProfileChanged()
        ServerRepository.onProfileChanged()
        ProfileSettingsSync.onProfileChanged()
    }

    suspend fun pushProfiles(profiles: List<ProfilePushPayload>) {
        if (AuthRepository.state.value.isAnonymous || !ServerConfigurationRepository.active.value.isCustom) {
            applyPayloadsLocally(profiles)
            if (!AuthRepository.state.value.isAnonymous) {
                saveCloudMetadataProfiles(_state.value.profiles)
            }
            return
        }
        try {
            val params = buildJsonObject {
                put("p_client_max_profiles", MAX_PROFILES)
                put("p_profiles", json.encodeToJsonElement(profiles))
                putSyncOriginClientId()
            }
            SupabaseProvider.client.postgrest.rpc("sync_push_profiles", params)
            pullProfiles()
        } catch (e: Throwable) {
            if (AuthRepository.signOutIfSessionInvalid(e, "Profile push")) return
            log.e(e) { "Failed to push profiles" }
        }
    }

    suspend fun createProfile(
        name: String,
        avatarColorHex: String,
        avatarId: String? = null,
        avatarUrl: String? = null,
        usesPrimaryAddons: Boolean = false,
        pin: String? = null,
    ) {
        val existing = _state.value.profiles
        val vipUnlocked = AuthRepository.hostSession.value?.vipUnlocked == true ||
            CineSessionPersistence.loadHostSession()?.vipUnlocked == true
        val maxAllowed = allowedMaxProfiles(vipUnlocked, existingCount = 0)
        if (existing.size >= maxAllowed) return
        val nextIndex = ((1..maxAllowed).toSet() - existing.map { it.profileIndex }.toSet()).minOrNull() ?: return
        val cleanPin = pin?.trim()?.takeIf { it.length == 4 && it.all(Char::isDigit) }
        val newSalt = if (cleanPin != null) generateProfilePinSalt() else null
        val newDigest = if (cleanPin != null && newSalt != null) {
            hashProfilePin(profileIndex = nextIndex, salt = newSalt, pin = cleanPin)
        } else {
            null
        }

        val allPayloads = existing.map { profile ->
            ProfilePushPayload(
                profileIndex = profile.profileIndex,
                name = profile.name,
                avatarColorHex = profile.avatarColorHex,
                usesPrimaryAddons = profile.usesPrimaryAddons,
                usesPrimaryPlugins = profile.usesPrimaryPlugins,
                avatarId = profile.avatarId,
                avatarUrl = profile.avatarUrl,
                profileBackgroundId = profile.profileBackgroundId,
                profileBackgroundUrl = profile.profileBackgroundUrl,
                pinEnabled = profile.pinEnabled,
                pinSalt = profile.pinSalt,
                pinDigest = profile.pinDigest,
            )
        } + ProfilePushPayload(
            profileIndex = nextIndex,
            name = name,
            avatarColorHex = avatarColorHex,
            usesPrimaryAddons = usesPrimaryAddons,
            avatarId = avatarId,
            avatarUrl = avatarUrl,
            pinEnabled = cleanPin != null,
            pinSalt = newSalt,
            pinDigest = newDigest,
        )

        pushProfiles(allPayloads)
        if (cleanPin != null) {
            rememberVerifiedPin(profileIndex = nextIndex, pin = cleanPin, fixedSalt = newSalt, fixedDigest = newDigest)
        }
    }

    suspend fun updateProfile(
        profileIndex: Int,
        name: String,
        avatarColorHex: String,
        avatarId: String? = null,
        avatarUrl: String? = null,
        profileBackgroundId: String? = null,
        profileBackgroundUrl: String? = null,
        usesPrimaryAddons: Boolean = false,
    ) {
        val allPayloads = _state.value.profiles.map { profile ->
            if (profile.profileIndex == profileIndex) {
                ProfilePushPayload(
                    profileIndex = profileIndex,
                    name = name,
                    avatarColorHex = avatarColorHex,
                    usesPrimaryAddons = usesPrimaryAddons,
                    avatarId = avatarId,
                    avatarUrl = avatarUrl,
                    profileBackgroundId = profileBackgroundId,
                    profileBackgroundUrl = profileBackgroundUrl,
                    pinEnabled = profile.pinEnabled,
                    pinSalt = profile.pinSalt,
                    pinDigest = profile.pinDigest,
                )
            } else {
                ProfilePushPayload(
                    profileIndex = profile.profileIndex,
                    name = profile.name,
                    avatarColorHex = profile.avatarColorHex,
                    usesPrimaryAddons = profile.usesPrimaryAddons,
                    usesPrimaryPlugins = profile.usesPrimaryPlugins,
                    avatarId = profile.avatarId,
                    avatarUrl = profile.avatarUrl,
                    profileBackgroundId = profile.profileBackgroundId,
                    profileBackgroundUrl = profile.profileBackgroundUrl,
                    pinEnabled = profile.pinEnabled,
                    pinSalt = profile.pinSalt,
                    pinDigest = profile.pinDigest,
                )
            }
        }

        pushProfiles(allPayloads)
    }

    suspend fun deleteProfile(profileIndex: Int) {
        if (profileIndex <= 1 && !ServerConfigurationRepository.active.value.isCustom) return
        if (AuthRepository.state.value.isAnonymous || !ServerConfigurationRepository.active.value.isCustom) {
            val remaining = _state.value.profiles.filter { it.profileIndex != profileIndex }
            ProfilePinCacheStorage.removePayload(profileIndex)
            ServerRepository.removeProfile(profileIndex)
            _state.value = _state.value.copy(
                profiles = remaining,
                activeProfile = if (_state.value.activeProfile?.profileIndex == profileIndex) remaining.firstOrNull() else _state.value.activeProfile,
            )
            if (_state.value.activeProfile != null) {
                activeProfileIndex = _state.value.activeProfile!!.profileIndex
            }
            persist()
            if (!AuthRepository.state.value.isAnonymous) {
                saveCloudMetadataProfiles(remaining)
            }
            return
        }
        try {
            val params = buildJsonObject {
                put("p_profile_id", profileIndex)
                putSyncOriginClientId()
            }
            SupabaseProvider.client.postgrest.rpc("sync_delete_profile_data", params)
            ServerRepository.removeProfile(profileIndex)
            pullProfiles()
        } catch (e: Throwable) {
            if (AuthRepository.signOutIfSessionInvalid(e, "Profile delete")) return
            log.e(e) { "Failed to delete profile $profileIndex" }
        }
    }

    suspend fun verifyPin(profileIndex: Int, pin: String): PinVerifyResult {
        if (AuthRepository.state.value !is AuthState.Authenticated || !ServerConfigurationRepository.active.value.isCustom) {
            return verifyPinLocally(profileIndex, pin)
        }

        return runCatching {
            val params = buildJsonObject {
                put("p_profile_id", profileIndex)
                put("p_pin", pin)
            }
            val result = SupabaseProvider.client.postgrest.rpc("verify_profile_pin", params)
            result.decodeSingle<PinVerifyResult>().also { verifyResult ->
                if (verifyResult.unlocked) {
                    pullProfiles()
                    rememberVerifiedPin(profileIndex = profileIndex, pin = pin)
                }
            }
        }.getOrElse { e ->
            log.e(e) { "Failed to verify pin" }
            verifyPinLocally(profileIndex, pin)
        }
    }

    suspend fun setPin(profileIndex: Int, pin: String, currentPin: String? = null): PinVerifyResult {
        if (AuthRepository.state.value !is AuthState.Authenticated) {
            return PinVerifyResult(unlocked = false, message = getString(Res.string.profile_pin_set_requires_internet))
        }
        if (!ServerConfigurationRepository.active.value.isCustom) {
            if (!currentPin.isNullOrBlank()) {
                val check = verifyPinLocally(profileIndex, currentPin)
                if (!check.unlocked) return check
            }
            val salt = generateProfilePinSalt()
            val digest = hashProfilePin(profileIndex = profileIndex, salt = salt, pin = pin)
            val updated = _state.value.profiles.map { p ->
                if (p.profileIndex == profileIndex) {
                    p.copy(pinEnabled = true, pinSalt = salt, pinDigest = digest)
                } else {
                    p
                }
            }
            _state.value = _state.value.copy(
                profiles = updated,
                activeProfile = updated.find { it.profileIndex == activeProfileIndex } ?: updated.firstOrNull(),
            )
            rememberVerifiedPin(profileIndex = profileIndex, pin = pin, fixedSalt = salt, fixedDigest = digest)
            persist()
            saveCloudMetadataProfiles(updated)
            return PinVerifyResult(unlocked = true)
        }

        return runCatching {
            val params = buildJsonObject {
                put("p_profile_id", profileIndex)
                put("p_pin", pin)
                currentPin?.let { put("p_current_pin", it) }
            }
            SupabaseProvider.client.postgrest.rpc("set_profile_pin", params)
            pullProfiles()
            rememberVerifiedPin(profileIndex = profileIndex, pin = pin)
            PinVerifyResult(unlocked = true)
        }.onFailure { e ->
            log.e(e) { "Failed to set pin" }
        }.getOrElse {
            PinVerifyResult(unlocked = false, message = getString(Res.string.profile_pin_set_failed))
        }
    }

    suspend fun clearPin(profileIndex: Int, currentPin: String? = null): PinVerifyResult {
        if (AuthRepository.state.value !is AuthState.Authenticated) {
            return PinVerifyResult(unlocked = false, message = getString(Res.string.profile_pin_clear_requires_internet))
        }
        if (!ServerConfigurationRepository.active.value.isCustom) {
            if (!currentPin.isNullOrBlank()) {
                val check = verifyPinLocally(profileIndex, currentPin)
                if (!check.unlocked) return check
            }
            val updated = _state.value.profiles.map { p ->
                if (p.profileIndex == profileIndex) {
                    p.copy(pinEnabled = false, pinSalt = null, pinDigest = null)
                } else {
                    p
                }
            }
            _state.value = _state.value.copy(
                profiles = updated,
                activeProfile = updated.find { it.profileIndex == activeProfileIndex } ?: updated.firstOrNull(),
            )
            ProfilePinCacheStorage.removePayload(profileIndex)
            persist()
            saveCloudMetadataProfiles(updated)
            return PinVerifyResult(unlocked = true)
        }

        return runCatching {
            val params = buildJsonObject {
                put("p_profile_id", profileIndex)
                currentPin?.let { put("p_current_pin", it) }
            }
            SupabaseProvider.client.postgrest.rpc("clear_profile_pin", params)
            pullProfiles()
            ProfilePinCacheStorage.removePayload(profileIndex)
            PinVerifyResult(unlocked = true)
        }.onFailure { e ->
            log.e(e) { "Failed to clear pin" }
        }.getOrElse {
            PinVerifyResult(unlocked = false, message = getString(Res.string.profile_pin_clear_failed))
        }
    }

    suspend fun clearPinWithPassword(profileIndex: Int, accountPassword: String): Boolean {
        if (!ServerConfigurationRepository.active.value.isCustom) {
            val email = (AuthRepository.state.value as? AuthState.Authenticated)?.email ?: return false
            val check = CineAuthClient.login(email, accountPassword)
            if (check.isSuccess) {
                clearPin(profileIndex, currentPin = null)
                return true
            }
            return false
        }
        return runCatching {
            val params = buildJsonObject {
                put("p_account_password", accountPassword)
                put("p_profile_id", profileIndex)
            }
            SupabaseProvider.client.postgrest.rpc("clear_profile_pin_with_account_password", params)
            pullProfiles()
            ProfilePinCacheStorage.removePayload(profileIndex)
            true
        }.onFailure { e ->
            log.e(e) { "Failed to clear pin with password" }
        }.getOrDefault(false)
    }

    suspend fun pullProfileLocks(): List<ProfileLockState> {
        if (!ServerConfigurationRepository.active.value.isCustom) {
            return _state.value.profiles.map {
                ProfileLockState(
                    profileIndex = it.profileIndex,
                    pinEnabled = it.pinEnabled,
                    pinLockedUntil = it.pinLockedUntil,
                )
            }
        }
        return runCatching {
            val result = SupabaseProvider.client.postgrest.rpc("sync_pull_profile_locks")
            result.decodeList<ProfileLockState>()
        }.getOrElse { e ->
            log.e(e) { "Failed to pull profile locks" }
            emptyList()
        }
    }

    private fun applyPayloadsLocally(payloads: List<ProfilePushPayload>) {
        val authState = AuthRepository.state.value as? AuthState.Authenticated ?: return
        val existingByIndex = _state.value.profiles.associateBy { it.profileIndex }
        val profiles = payloads.map { p ->
            val prev = existingByIndex[p.profileIndex]
            NuvioProfile(
                id = prev?.id?.ifBlank { "profile_${authState.userId.take(8)}_${p.profileIndex}" }
                    ?: "profile_${authState.userId.take(8)}_${p.profileIndex}",
                userId = authState.userId,
                profileIndex = p.profileIndex,
                name = p.name,
                avatarColorHex = p.avatarColorHex,
                avatarId = p.avatarId,
                avatarUrl = p.avatarUrl,
                profileBackgroundId = p.profileBackgroundId,
                profileBackgroundUrl = p.profileBackgroundUrl,
                usesPrimaryAddons = p.usesPrimaryAddons,
                usesPrimaryPlugins = p.usesPrimaryPlugins,
                pinEnabled = p.pinEnabled ?: prev?.pinEnabled ?: false,
                pinSalt = p.pinSalt ?: prev?.pinSalt,
                pinDigest = p.pinDigest ?: prev?.pinDigest,
                pinLockedUntil = prev?.pinLockedUntil,
            )
        }.sortedBy { it.profileIndex }
        _state.value = _state.value.copy(
            profiles = profiles,
            isLoaded = true,
            activeProfile = profiles.find { it.profileIndex == activeProfileIndex } ?: profiles.firstOrNull(),
        )
        if (_state.value.activeProfile != null) {
            activeProfileIndex = _state.value.activeProfile!!.profileIndex
        }
        syncPinCache(profiles)
        persist()
    }

    private fun decodeStoredPayload(): StoredProfilePayload? {
        val payload = ProfileStorage.loadPayload().orEmpty().trim()
        if (payload.isEmpty()) return null

        return runCatching {
            json.decodeFromString<StoredProfilePayload>(payload)
        }.getOrNull()
    }

    private fun applyStoredPayload(stored: StoredProfilePayload) {
        val profiles = stored.profiles.sortedBy { it.profileIndex }
        activeProfileIndex = stored.activeProfileIndex
        _state.value = ProfileState(
            profiles = profiles,
            activeProfile = profiles.find { it.profileIndex == activeProfileIndex } ?: profiles.firstOrNull(),
            isLoaded = profiles.isNotEmpty(),
            hasEverSelectedProfile = stored.hasEverSelectedProfile,
            rememberLastProfileEnabled = stored.rememberLastProfileEnabled,
        )
        _state.value.activeProfile?.let { activeProfileIndex = it.profileIndex }
        syncPinCache(profiles)
    }

    private fun rememberVerifiedPin(
        profileIndex: Int,
        pin: String,
        fixedSalt: String? = null,
        fixedDigest: String? = null,
    ) {
        val profile = _state.value.profiles.find { it.profileIndex == profileIndex }
        val salt = fixedSalt ?: profile?.pinSalt ?: generateProfilePinSalt()
        val digest = fixedDigest ?: hashProfilePin(profileIndex = profileIndex, salt = salt, pin = pin)
        val payload = CachedProfilePinPayload(
            salt = salt,
            digest = digest,
            profileUpdatedAt = profile?.updatedAt.orEmpty(),
        )
        ProfilePinCacheStorage.savePayload(profileIndex, json.encodeToString(payload))
    }

    private fun verifyPinLocally(profileIndex: Int, pin: String): PinVerifyResult {
        val profile = _state.value.profiles.find { it.profileIndex == profileIndex }
        if (profile?.pinEnabled != true) {
            return PinVerifyResult(unlocked = true)
        }

        val cloudSalt = profile.pinSalt?.takeIf { it.isNotBlank() }
        val cloudDigest = profile.pinDigest?.takeIf { it.isNotBlank() }
        if (cloudSalt != null && cloudDigest != null) {
            val computed = hashProfilePin(profileIndex = profileIndex, salt = cloudSalt, pin = pin)
            return if (computed == cloudDigest) {
                rememberVerifiedPin(profileIndex = profileIndex, pin = pin, fixedSalt = cloudSalt, fixedDigest = cloudDigest)
                PinVerifyResult(unlocked = true)
            } else {
                PinVerifyResult(unlocked = false, message = localizedString(Res.string.pin_incorrect))
            }
        }

        val payload = ProfilePinCacheStorage.loadPayload(profileIndex).orEmpty().trim()
        if (payload.isEmpty()) {
            return PinVerifyResult(
                unlocked = false,
                message = localizedString(Res.string.profile_pin_offline_verification_requires_online),
            )
        }

        val cached = runCatching {
            json.decodeFromString<CachedProfilePinPayload>(payload)
        }.getOrNull() ?: return PinVerifyResult(
            unlocked = false,
            message = localizedString(Res.string.profile_pin_offline_verification_requires_online),
        )

        if (
            cached.profileUpdatedAt.isNotBlank() &&
            profile.updatedAt.isNotBlank() &&
            cached.profileUpdatedAt != profile.updatedAt
        ) {
            ProfilePinCacheStorage.removePayload(profileIndex)
            return PinVerifyResult(
                unlocked = false,
                message = localizedString(Res.string.profile_pin_changed_requires_refresh),
            )
        }

        val digest = hashProfilePin(profileIndex = profileIndex, salt = cached.salt, pin = pin)
        return if (digest == cached.digest) {
            PinVerifyResult(unlocked = true)
        } else {
            PinVerifyResult(unlocked = false, message = localizedString(Res.string.pin_incorrect))
        }
    }

    private fun syncPinCache(profiles: List<NuvioProfile>) {
        val profilesByIndex = profiles.associateBy { it.profileIndex }
        for (profileIndex in 1..MAX_PROFILES) {
            val profile = profilesByIndex[profileIndex]
            if (profile == null || !profile.pinEnabled) {
                ProfilePinCacheStorage.removePayload(profileIndex)
                continue
            }

            if (!profile.pinSalt.isNullOrBlank() && !profile.pinDigest.isNullOrBlank()) {
                val payload = CachedProfilePinPayload(
                    salt = profile.pinSalt,
                    digest = profile.pinDigest,
                    profileUpdatedAt = profile.updatedAt,
                )
                ProfilePinCacheStorage.savePayload(profileIndex, json.encodeToString(payload))
                continue
            }

            val raw = ProfilePinCacheStorage.loadPayload(profileIndex).orEmpty().trim()
            if (raw.isEmpty()) continue

            val cached = runCatching {
                json.decodeFromString<CachedProfilePinPayload>(raw)
            }.getOrNull() ?: run {
                ProfilePinCacheStorage.removePayload(profileIndex)
                continue
            }

            if (
                cached.profileUpdatedAt.isNotBlank() &&
                profile.updatedAt.isNotBlank() &&
                cached.profileUpdatedAt != profile.updatedAt
            ) {
                ProfilePinCacheStorage.removePayload(profileIndex)
            }
        }
    }

    private fun persist() {
        val authState = AuthRepository.state.value as? AuthState.Authenticated ?: return
        val state = _state.value
        ProfileStorage.savePayload(
            json.encodeToString(
                StoredProfilePayload(
                    userId = authState.userId,
                    activeProfileIndex = activeProfileIndex,
                    hasEverSelectedProfile = state.hasEverSelectedProfile,
                    rememberLastProfileEnabled = state.rememberLastProfileEnabled,
                    profiles = state.profiles,
                ),
            ),
        )
    }
}

@kotlinx.serialization.Serializable
data class ProfileLockState(
    @kotlinx.serialization.SerialName("profile_index") val profileIndex: Int,
    @kotlinx.serialization.SerialName("pin_enabled") val pinEnabled: Boolean = false,
    @kotlinx.serialization.SerialName("pin_locked_until") val pinLockedUntil: String? = null,
)

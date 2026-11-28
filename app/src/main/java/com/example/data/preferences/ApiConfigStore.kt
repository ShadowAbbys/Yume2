package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "nexo_prefs")

enum class AiProvider(
    val displayName: String,
    val defaultModel: String,
    val suggestedModels: List<String>
) {
    GEMINI(
        displayName = "Gemini",
        defaultModel = "gemini-3.1-flash-lite",
        suggestedModels = listOf(
            "gemini-3.1-flash-lite",
            "gemini-3-flash-preview",
            "gemini-3.1-pro-preview",
            "gemini-2.5-flash-lite",
            "gemini-2.5-pro",
            "gemini-2.5-flash",
            "gemini-2.0-flash"
        )
    ),
    OPENAI(
        displayName = "OpenAI",
        defaultModel = "gpt-4o-mini",
        suggestedModels = listOf(
            "gpt-4o-mini",
            "gpt-4o",
            "gpt-4.1-mini",
            "gpt-4.1",
            "o3-mini",
            "o4-mini"
        )
    ),
    CUSTOM(
        displayName = "Compatible",
        defaultModel = "llama-3.3-70b-versatile",
        suggestedModels = listOf(
            "llama-3.3-70b-versatile",
            "deepseek-chat",
            "deepseek-reasoner",
            "qwen-2.5-72b-instruct",
            "mistral-large-latest",
            "gpt-4o-mini"
        )
    ),
    GEMINI_NANO(
        displayName = "Sin conexión (Nano)",
        defaultModel = "gemini-nano",
        suggestedModels = listOf("gemini-nano")
    )
}

enum class OfflineChatStorageMode {
    INTEGRATE_BASE,
    SEPARATE_OFFLINE,
    DO_NOT_SAVE
}

enum class AppLanguage(
    val tag: String,
    val nativeName: String,
    val aiInstructionName: String
) {
    SYSTEM("", "Sistema", ""),
    SPANISH("es", "Español", "Spanish"),
    ENGLISH("en", "English", "English"),
    PORTUGUESE("pt", "Português", "Portuguese"),
    FRENCH("fr", "Français", "French"),
    GERMAN("de", "Deutsch", "German"),
    ITALIAN("it", "Italiano", "Italian"),
    JAPANESE("ja", "日本語", "Japanese")
}

enum class ThemeMode(val label: String) {
    SYSTEM("Sistema"),
    LIGHT("Claro"),
    DARK("Oscuro"),
    AMOLED("OLED")
}

enum class AppThemePalette(val label: String) {
    PASTEL_PINK("Rosa pastel"),
    MESSENGER_BLUE("Azul"),
    EMERALD("Esmeralda"),
    AMETHYST("Amatista"),
    CORAL("Coral"),
    INDIGO("Índigo"),
    AMBER("Ámbar"),
    GRAPHITE("Grafito")
}

enum class BubbleShapeStyle(val label: String) {
    CLASSIC("Clásica"),
    ROUNDED("Suave"),
    EDITORIAL("Editorial")
}

enum class ChatBackgroundStyle(val label: String) {
    CLEAN("Limpio"),
    TINTED("Sutil"),
    DOTS("Puntos")
}

enum class ChatWallpaperScaleMode(val label: String) {
    COVER("Llenar"),
    CONTAIN("Ajustar")
}

data class ApiConfig(
    val apiKey: String = "",
    val provider: AiProvider = AiProvider.GEMINI,
    val model: String = AiProvider.GEMINI.defaultModel,
    val customBaseUrl: String = "https://api.openai.com/v1",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themePalette: AppThemePalette = AppThemePalette.PASTEL_PINK,
    val bubbleShapeStyle: BubbleShapeStyle = BubbleShapeStyle.CLASSIC,
    val chatBackgroundStyle: ChatBackgroundStyle = ChatBackgroundStyle.CLEAN,
    val chatWallpaperPath: String? = null,
    val chatWallpaperOpacity: Float = 0.85f,
    val chatWallpaperDim: Float = 0.20f,
    val chatWallpaperBlurDp: Float = 0f,
    val chatWallpaperScaleMode: ChatWallpaperScaleMode = ChatWallpaperScaleMode.COVER,
    val chatBubbleOpacity: Float = 1.0f,
    val chatTextScale: Float = 1.0f,
    val customOutgoingBubbleColor: Long? = null,
    val customIncomingBubbleColor: Long? = null,
    val userName: String = "",
    val userUsername: String = "",
    val userAvatarPath: String? = null,
    val userAboutForAi: String = "",
    val macroOnboardingShown: Boolean = false,
    val betaWelcomeShown: Boolean = false,
    val chatReminderEnabled: Boolean = true,
    val chatReminderIntervalHours: Int = DEFAULT_REMINDER_INTERVAL_HOURS,
    val lastUserActivityAt: Long = 0L,
    val lastKnownVersionCode: Int = 0,
    val lastKnownVersionName: String = "",
    val offlineChatStorageMode: OfflineChatStorageMode = OfflineChatStorageMode.INTEGRATE_BASE,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val appTutorialShown: Boolean = false,
    val userFullBodyPhotoPath: String? = null,
    val userSpritePath: String? = null,
    val userSpriteDnaJson: String = "",
    val virtualHomeStyleId: String = "chibi_cozy",
    val lastAccountUid: String = "",
    val accountEmail: String = "",
    val accountDisplayName: String = "",
    val accountPhotoUrl: String = "",
    val deletedBuiltInPersonaIds: Set<String> = emptySet(),
    val customMacroCategories: List<String> = emptyList(),
    val clientUpdatedAt: Long = 0L
) {
    val hasApiKey: Boolean
        get() = apiKey.isNotBlank()

    val isOfflineNano: Boolean
        get() = provider == AiProvider.GEMINI_NANO

    val isAiReady: Boolean
        get() = apiKey.isNotBlank() || provider == AiProvider.GEMINI_NANO

    val hasUserProfile: Boolean
        get() = userName.isNotBlank() ||
            userUsername.isNotBlank() ||
            !userAvatarPath.isNullOrBlank() ||
            userAboutForAi.isNotBlank()

    companion object {
        const val DEFAULT_REMINDER_INTERVAL_HOURS = 12
        val REMINDER_INTERVAL_OPTIONS = listOf(6, 12, 24, 48)
    }
}

class ApiConfigStore(private val context: Context) {

    private object Keys {
        val API_KEY = stringPreferencesKey("api_key")
        val PROVIDER = stringPreferencesKey("provider")
        val MODEL = stringPreferencesKey("model")
        val CUSTOM_BASE_URL = stringPreferencesKey("custom_base_url")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_PALETTE = stringPreferencesKey("theme_palette")
        val BUBBLE_SHAPE = stringPreferencesKey("bubble_shape")
        val CHAT_BG_STYLE = stringPreferencesKey("chat_bg_style")
        val CHAT_WALLPAPER_PATH = stringPreferencesKey("chat_wallpaper_path")
        val CHAT_WALLPAPER_OPACITY = floatPreferencesKey("chat_wallpaper_opacity")
        val CHAT_WALLPAPER_DIM = floatPreferencesKey("chat_wallpaper_dim")
        val CHAT_WALLPAPER_BLUR_DP = floatPreferencesKey("chat_wallpaper_blur_dp")
        val CHAT_WALLPAPER_SCALE_MODE = stringPreferencesKey("chat_wallpaper_scale_mode")
        val CHAT_BUBBLE_OPACITY = floatPreferencesKey("chat_bubble_opacity")
        val CHAT_TEXT_SCALE = floatPreferencesKey("chat_text_scale")
        val CUSTOM_OUTGOING_BUBBLE_COLOR = longPreferencesKey("custom_outgoing_bubble_color")
        val CUSTOM_INCOMING_BUBBLE_COLOR = longPreferencesKey("custom_incoming_bubble_color")
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_USERNAME = stringPreferencesKey("user_username")
        val USER_AVATAR_PATH = stringPreferencesKey("user_avatar_path")
        val USER_ABOUT_FOR_AI = stringPreferencesKey("user_about_for_ai")
        val MACRO_ONBOARDING_SHOWN = booleanPreferencesKey("macro_onboarding_shown")
        val BETA_WELCOME_SHOWN = booleanPreferencesKey("beta_welcome_shown")
        val CHAT_REMINDER_ENABLED = booleanPreferencesKey("chat_reminder_enabled")
        val CHAT_REMINDER_INTERVAL_HOURS = intPreferencesKey("chat_reminder_interval_hours")
        val LAST_USER_ACTIVITY_AT = longPreferencesKey("last_user_activity_at")
        val LAST_KNOWN_VERSION_CODE = intPreferencesKey("last_known_version_code")
        val LAST_KNOWN_VERSION_NAME = stringPreferencesKey("last_known_version_name")
        val OFFLINE_CHAT_STORAGE_MODE = stringPreferencesKey("offline_chat_storage_mode")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val MIGRATED_GEMINI_31_FLASH_LITE = booleanPreferencesKey("migrated_gemini_31_flash_lite")
        val APP_TUTORIAL_SHOWN = booleanPreferencesKey("app_tutorial_shown")
        val USER_FULL_BODY_PHOTO_PATH = stringPreferencesKey("user_full_body_photo_path")
        val USER_SPRITE_PATH = stringPreferencesKey("user_sprite_path")
        val USER_SPRITE_DNA_JSON = stringPreferencesKey("user_sprite_dna_json")
        val VIRTUAL_HOME_STYLE_ID = stringPreferencesKey("virtual_home_style_id")
        val LAST_ACCOUNT_UID = stringPreferencesKey("last_account_uid")
        val ACCOUNT_EMAIL = stringPreferencesKey("account_email")
        val ACCOUNT_DISPLAY_NAME = stringPreferencesKey("account_display_name")
        val ACCOUNT_PHOTO_URL = stringPreferencesKey("account_photo_url")
        val DELETED_BUILT_IN_PERSONA_IDS = stringPreferencesKey("deleted_built_in_persona_ids")
        val CUSTOM_MACRO_CATEGORIES = stringPreferencesKey("custom_macro_categories")
        val CONFIG_CLIENT_UPDATED_AT = longPreferencesKey("config_client_updated_at")
    }

    val configFlow: Flow<ApiConfig> = context.dataStore.data.map { prefs ->
        val provider = runCatching {
            AiProvider.valueOf(prefs[Keys.PROVIDER] ?: AiProvider.GEMINI.name)
        }.getOrDefault(AiProvider.GEMINI)

        val themeMode = runCatching {
            ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name)
        }.getOrDefault(ThemeMode.SYSTEM)

        val themePalette = runCatching {
            AppThemePalette.valueOf(prefs[Keys.THEME_PALETTE] ?: AppThemePalette.PASTEL_PINK.name)
        }.getOrDefault(AppThemePalette.PASTEL_PINK)

        val bubbleShape = runCatching {
            BubbleShapeStyle.valueOf(prefs[Keys.BUBBLE_SHAPE] ?: BubbleShapeStyle.CLASSIC.name)
        }.getOrDefault(BubbleShapeStyle.CLASSIC)

        val chatBgStyle = runCatching {
            ChatBackgroundStyle.valueOf(prefs[Keys.CHAT_BG_STYLE] ?: ChatBackgroundStyle.CLEAN.name)
        }.getOrDefault(ChatBackgroundStyle.CLEAN)

        val wallpaperScaleMode = runCatching {
            ChatWallpaperScaleMode.valueOf(
                prefs[Keys.CHAT_WALLPAPER_SCALE_MODE] ?: ChatWallpaperScaleMode.COVER.name
            )
        }.getOrDefault(ChatWallpaperScaleMode.COVER)

        val savedInterval = prefs[Keys.CHAT_REMINDER_INTERVAL_HOURS]
            ?: ApiConfig.DEFAULT_REMINDER_INTERVAL_HOURS
        val validInterval = if (savedInterval in ApiConfig.REMINDER_INTERVAL_OPTIONS) {
            savedInterval
        } else {
            ApiConfig.DEFAULT_REMINDER_INTERVAL_HOURS
        }

        val offlineStorageMode = runCatching {
            OfflineChatStorageMode.valueOf(
                prefs[Keys.OFFLINE_CHAT_STORAGE_MODE] ?: OfflineChatStorageMode.INTEGRATE_BASE.name
            )
        }.getOrDefault(OfflineChatStorageMode.INTEGRATE_BASE)

        val appLanguage = runCatching {
            AppLanguage.valueOf(prefs[Keys.APP_LANGUAGE] ?: AppLanguage.SYSTEM.name)
        }.getOrDefault(AppLanguage.SYSTEM)

        ApiConfig(
            apiKey = prefs[Keys.API_KEY] ?: "",
            provider = provider,
            model = prefs[Keys.MODEL]?.takeIf { it.isNotBlank() } ?: provider.defaultModel,
            customBaseUrl = prefs[Keys.CUSTOM_BASE_URL]?.takeIf { it.isNotBlank() }
                ?: "https://api.openai.com/v1",
            themeMode = themeMode,
            themePalette = themePalette,
            bubbleShapeStyle = bubbleShape,
            chatBackgroundStyle = chatBgStyle,
            chatWallpaperPath = prefs[Keys.CHAT_WALLPAPER_PATH]?.takeIf { it.isNotBlank() },
            chatWallpaperOpacity = (prefs[Keys.CHAT_WALLPAPER_OPACITY] ?: 0.85f).coerceIn(0f, 1f),
            chatWallpaperDim = (prefs[Keys.CHAT_WALLPAPER_DIM] ?: 0.20f).coerceIn(0f, 0.85f),
            chatWallpaperBlurDp = (prefs[Keys.CHAT_WALLPAPER_BLUR_DP] ?: 0f).coerceIn(0f, 24f),
            chatWallpaperScaleMode = wallpaperScaleMode,
            chatBubbleOpacity = (prefs[Keys.CHAT_BUBBLE_OPACITY] ?: 1.0f).coerceIn(0.45f, 1f),
            chatTextScale = (prefs[Keys.CHAT_TEXT_SCALE] ?: 1.0f).coerceIn(0.85f, 1.30f),
            customOutgoingBubbleColor = prefs[Keys.CUSTOM_OUTGOING_BUBBLE_COLOR],
            customIncomingBubbleColor = prefs[Keys.CUSTOM_INCOMING_BUBBLE_COLOR],
            userName = prefs[Keys.USER_NAME] ?: "",
            userUsername = prefs[Keys.USER_USERNAME] ?: "",
            userAvatarPath = prefs[Keys.USER_AVATAR_PATH]?.takeIf { it.isNotBlank() },
            userAboutForAi = prefs[Keys.USER_ABOUT_FOR_AI] ?: "",
            macroOnboardingShown = prefs[Keys.MACRO_ONBOARDING_SHOWN] ?: false,
            betaWelcomeShown = prefs[Keys.BETA_WELCOME_SHOWN] ?: false,
            chatReminderEnabled = prefs[Keys.CHAT_REMINDER_ENABLED] ?: true,
            chatReminderIntervalHours = validInterval,
            lastUserActivityAt = prefs[Keys.LAST_USER_ACTIVITY_AT] ?: 0L,
            lastKnownVersionCode = prefs[Keys.LAST_KNOWN_VERSION_CODE] ?: 0,
            lastKnownVersionName = prefs[Keys.LAST_KNOWN_VERSION_NAME] ?: "",
            offlineChatStorageMode = offlineStorageMode,
            appLanguage = appLanguage,
            appTutorialShown = prefs[Keys.APP_TUTORIAL_SHOWN] ?: false,
            userFullBodyPhotoPath = prefs[Keys.USER_FULL_BODY_PHOTO_PATH]?.takeIf { it.isNotBlank() },
            userSpritePath = prefs[Keys.USER_SPRITE_PATH]?.takeIf { it.isNotBlank() },
            userSpriteDnaJson = prefs[Keys.USER_SPRITE_DNA_JSON] ?: "",
            virtualHomeStyleId = prefs[Keys.VIRTUAL_HOME_STYLE_ID]?.takeIf { it.isNotBlank() } ?: "chibi_cozy",
            lastAccountUid = prefs[Keys.LAST_ACCOUNT_UID] ?: "",
            accountEmail = prefs[Keys.ACCOUNT_EMAIL] ?: "",
            accountDisplayName = prefs[Keys.ACCOUNT_DISPLAY_NAME] ?: "",
            accountPhotoUrl = prefs[Keys.ACCOUNT_PHOTO_URL] ?: "",
            deletedBuiltInPersonaIds = (prefs[Keys.DELETED_BUILT_IN_PERSONA_IDS] ?: "")
                .split(",")
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .toSet(),
            customMacroCategories = decodeStringList(prefs[Keys.CUSTOM_MACRO_CATEGORIES]),
            clientUpdatedAt = prefs[Keys.CONFIG_CLIENT_UPDATED_AT] ?: 0L
        )
    }

    suspend fun saveConfig(
        apiKey: String,
        provider: AiProvider,
        model: String,
        customBaseUrl: String
    ) {
        val trimmedKey = apiKey.trim()
        val cleanModel = model.trim().ifBlank { provider.defaultModel }
        val cleanUrl = customBaseUrl.trim().trimEnd('/').ifBlank { "https://api.openai.com/v1" }
        context.dataStore.edit { prefs ->
            prefs[Keys.API_KEY] = trimmedKey
            prefs[Keys.PROVIDER] = provider.name
            prefs[Keys.MODEL] = cleanModel
            prefs[Keys.CUSTOM_BASE_URL] = cleanUrl
            prefs[Keys.CONFIG_CLIENT_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun clearApiKey() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.API_KEY)
            prefs[Keys.CONFIG_CLIENT_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun enableOfflineNanoProvider() {
        context.dataStore.edit { prefs ->
            prefs[Keys.PROVIDER] = AiProvider.GEMINI_NANO.name
            prefs[Keys.MODEL] = AiProvider.GEMINI_NANO.defaultModel
            prefs[Keys.CONFIG_CLIENT_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun setOfflineChatStorageMode(mode: OfflineChatStorageMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.OFFLINE_CHAT_STORAGE_MODE] = mode.name
            prefs[Keys.CONFIG_CLIENT_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        com.example.util.LocalePreferenceHelper.applyAppLocale(context, language.tag)
        context.dataStore.edit { prefs ->
            prefs[Keys.APP_LANGUAGE] = language.name
            prefs[Keys.CONFIG_CLIENT_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun setThemeMode(themeMode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = themeMode.name
            prefs[Keys.CONFIG_CLIENT_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun setThemePalette(palette: AppThemePalette) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_PALETTE] = palette.name
            prefs[Keys.CONFIG_CLIENT_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun setBubbleShapeStyle(style: BubbleShapeStyle) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BUBBLE_SHAPE] = style.name
            prefs[Keys.CONFIG_CLIENT_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun setChatBackgroundStyle(style: ChatBackgroundStyle) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CHAT_BG_STYLE] = style.name
            prefs[Keys.CONFIG_CLIENT_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun setChatWallpaperPath(path: String?) {
        context.dataStore.edit { prefs ->
            if (path.isNullOrBlank()) {
                prefs.remove(Keys.CHAT_WALLPAPER_PATH)
            } else {
                prefs[Keys.CHAT_WALLPAPER_PATH] = path
            }
            prefs[Keys.CONFIG_CLIENT_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun setChatWallpaperOpacity(opacity: Float) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CHAT_WALLPAPER_OPACITY] = opacity.coerceIn(0f, 1f)
            prefs[Keys.CONFIG_CLIENT_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun setChatWallpaperDim(dim: Float) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CHAT_WALLPAPER_DIM] = dim.coerceIn(0f, 0.85f)
            prefs[Keys.CONFIG_CLIENT_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun setChatWallpaperBlurDp(blurDp: Float) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CHAT_WALLPAPER_BLUR_DP] = blurDp.coerceIn(0f, 24f)
            prefs[Keys.CONFIG_CLIENT_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun setChatWallpaperScaleMode(mode: ChatWallpaperScaleMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CHAT_WALLPAPER_SCALE_MODE] = mode.name
            prefs[Keys.CONFIG_CLIENT_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun setChatBubbleOpacity(opacity: Float) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CHAT_BUBBLE_OPACITY] = opacity.coerceIn(0.45f, 1f)
            prefs[Keys.CONFIG_CLIENT_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun setChatTextScale(scale: Float) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CHAT_TEXT_SCALE] = scale.coerceIn(0.85f, 1.30f)
            prefs[Keys.CONFIG_CLIENT_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun setCustomOutgoingBubbleColor(argb: Long?) {
        context.dataStore.edit { prefs ->
            if (argb == null) {
                prefs.remove(Keys.CUSTOM_OUTGOING_BUBBLE_COLOR)
            } else {
                prefs[Keys.CUSTOM_OUTGOING_BUBBLE_COLOR] = argb
            }
            prefs[Keys.CONFIG_CLIENT_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun setCustomIncomingBubbleColor(argb: Long?) {
        context.dataStore.edit { prefs ->
            if (argb == null) {
                prefs.remove(Keys.CUSTOM_INCOMING_BUBBLE_COLOR)
            } else {
                prefs[Keys.CUSTOM_INCOMING_BUBBLE_COLOR] = argb
            }
            prefs[Keys.CONFIG_CLIENT_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun resetAdvancedChatTheme() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.CHAT_WALLPAPER_PATH)
            prefs.remove(Keys.CHAT_WALLPAPER_OPACITY)
            prefs.remove(Keys.CHAT_WALLPAPER_DIM)
            prefs.remove(Keys.CHAT_WALLPAPER_BLUR_DP)
            prefs.remove(Keys.CHAT_WALLPAPER_SCALE_MODE)
            prefs.remove(Keys.CHAT_BUBBLE_OPACITY)
            prefs.remove(Keys.CHAT_TEXT_SCALE)
            prefs.remove(Keys.CUSTOM_OUTGOING_BUBBLE_COLOR)
            prefs.remove(Keys.CUSTOM_INCOMING_BUBBLE_COLOR)
            prefs[Keys.CHAT_BG_STYLE] = ChatBackgroundStyle.CLEAN.name
            prefs[Keys.CONFIG_CLIENT_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun saveUserProfile(
        name: String,
        username: String = "",
        avatarPath: String?,
        bannerPath: String?,
        aboutForAi: String
    ) {
        val cleanUsername = sanitizeUsername(username)
        context.dataStore.edit { prefs ->
            prefs[Keys.USER_NAME] = name.trim()
            if (cleanUsername.isBlank()) {
                prefs.remove(Keys.USER_USERNAME)
            } else {
                prefs[Keys.USER_USERNAME] = cleanUsername
            }
            if (avatarPath.isNullOrBlank()) {
                prefs.remove(Keys.USER_AVATAR_PATH)
            } else {
                prefs[Keys.USER_AVATAR_PATH] = avatarPath
            }
            if (bannerPath.isNullOrBlank()) {
                prefs.remove(Keys.USER_FULL_BODY_PHOTO_PATH)
            } else {
                prefs[Keys.USER_FULL_BODY_PHOTO_PATH] = bannerPath
            }
            prefs[Keys.USER_ABOUT_FOR_AI] = aboutForAi.trim()
            prefs[Keys.CONFIG_CLIENT_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun setMacroOnboardingShown(shown: Boolean = true) {
        context.dataStore.edit { prefs ->
            prefs[Keys.MACRO_ONBOARDING_SHOWN] = shown
            prefs[Keys.CONFIG_CLIENT_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun setBetaWelcomeShown(shown: Boolean = true) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BETA_WELCOME_SHOWN] = shown
            prefs[Keys.CONFIG_CLIENT_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun setAppTutorialShown(shown: Boolean = true) {
        context.dataStore.edit { prefs ->
            prefs[Keys.APP_TUTORIAL_SHOWN] = shown
            prefs[Keys.CONFIG_CLIENT_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun saveUserVirtualHomeSprite(
        fullBodyPhotoPath: String?,
        spritePath: String?,
        dnaJson: String,
        styleId: String
    ) {
        context.dataStore.edit { prefs ->
            if (fullBodyPhotoPath.isNullOrBlank()) {
                prefs.remove(Keys.USER_FULL_BODY_PHOTO_PATH)
            } else {
                prefs[Keys.USER_FULL_BODY_PHOTO_PATH] = fullBodyPhotoPath
            }
            if (spritePath.isNullOrBlank()) {
                prefs.remove(Keys.USER_SPRITE_PATH)
            } else {
                prefs[Keys.USER_SPRITE_PATH] = spritePath
            }
            prefs[Keys.USER_SPRITE_DNA_JSON] = dnaJson
            prefs[Keys.VIRTUAL_HOME_STYLE_ID] = styleId
            prefs[Keys.CONFIG_CLIENT_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun setChatReminderEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CHAT_REMINDER_ENABLED] = enabled
            prefs[Keys.CONFIG_CLIENT_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun setChatReminderIntervalHours(hours: Int) {
        val safeHours = if (hours in ApiConfig.REMINDER_INTERVAL_OPTIONS) {
            hours
        } else {
            ApiConfig.DEFAULT_REMINDER_INTERVAL_HOURS
        }
        context.dataStore.edit { prefs ->
            prefs[Keys.CHAT_REMINDER_INTERVAL_HOURS] = safeHours
            prefs[Keys.CONFIG_CLIENT_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun recordUserActivity(timestampMillis: Long = System.currentTimeMillis()) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_USER_ACTIVITY_AT] = timestampMillis
        }
    }

    suspend fun getLastAccountUid(): String =
        context.dataStore.data.first()[Keys.LAST_ACCOUNT_UID].orEmpty()

    suspend fun setAccountSessionInfo(
        uid: String,
        email: String?,
        displayName: String?,
        photoUrl: String?
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_ACCOUNT_UID] = uid
            if (!email.isNullOrBlank()) prefs[Keys.ACCOUNT_EMAIL] = email else prefs.remove(Keys.ACCOUNT_EMAIL)
            if (!displayName.isNullOrBlank()) prefs[Keys.ACCOUNT_DISPLAY_NAME] = displayName else prefs.remove(Keys.ACCOUNT_DISPLAY_NAME)
            if (!photoUrl.isNullOrBlank()) prefs[Keys.ACCOUNT_PHOTO_URL] = photoUrl else prefs.remove(Keys.ACCOUNT_PHOTO_URL)
            if (prefs[Keys.USER_NAME].isNullOrBlank() && !displayName.isNullOrBlank()) {
                prefs[Keys.USER_NAME] = displayName.trim()
            }
        }
    }



    suspend fun clearForAccountSwitch() {
        context.dataStore.edit { prefs ->
            val savedVersionCode = prefs[Keys.LAST_KNOWN_VERSION_CODE]
            val savedVersionName = prefs[Keys.LAST_KNOWN_VERSION_NAME]
            val migrated = prefs[Keys.MIGRATED_GEMINI_31_FLASH_LITE]
            prefs.clear()
            if (savedVersionCode != null) prefs[Keys.LAST_KNOWN_VERSION_CODE] = savedVersionCode
            if (savedVersionName != null) prefs[Keys.LAST_KNOWN_VERSION_NAME] = savedVersionName
            if (migrated != null) prefs[Keys.MIGRATED_GEMINI_31_FLASH_LITE] = migrated
        }
    }

    suspend fun markBuiltInPersonaDeleted(personaId: String) {
        val clean = personaId.trim()
        if (clean.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.DELETED_BUILT_IN_PERSONA_IDS] ?: "")
                .split(",")
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .toMutableSet()
            current.add(clean)
            prefs[Keys.DELETED_BUILT_IN_PERSONA_IDS] = current.joinToString(",")
            prefs[Keys.CONFIG_CLIENT_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun bumpClientUpdatedAt(timestampMillis: Long = System.currentTimeMillis()) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CONFIG_CLIENT_UPDATED_AT] = timestampMillis
        }
    }

    suspend fun recordCurrentAppVersion(versionCode: Int, versionName: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_KNOWN_VERSION_CODE] = versionCode
            prefs[Keys.LAST_KNOWN_VERSION_NAME] = versionName
        }
    }

    suspend fun migrateLegacyBaseModelIfNeeded() {
        context.dataStore.edit { prefs ->
            val alreadyMigrated = prefs[Keys.MIGRATED_GEMINI_31_FLASH_LITE] ?: false
            if (!alreadyMigrated) {
                val savedProvider = prefs[Keys.PROVIDER] ?: AiProvider.GEMINI.name
                val savedModel = prefs[Keys.MODEL]
                if (savedProvider == AiProvider.GEMINI.name && savedModel == "gemini-2.5-flash") {
                    prefs[Keys.MODEL] = AiProvider.GEMINI.defaultModel
                }
                prefs[Keys.MIGRATED_GEMINI_31_FLASH_LITE] = true
            }
        }
    }

    suspend fun addCustomMacroCategory(category: String) {
        val clean = category.trim()
        if (clean.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = decodeStringList(prefs[Keys.CUSTOM_MACRO_CATEGORIES]).toMutableList()
            if (current.none { it.equals(clean, ignoreCase = true) }) {
                current.add(clean)
                prefs[Keys.CUSTOM_MACRO_CATEGORIES] = encodeStringList(current)
                prefs[Keys.CONFIG_CLIENT_UPDATED_AT] = System.currentTimeMillis()
            }
        }
    }

    suspend fun renameCustomMacroCategory(oldCategory: String, newCategory: String) {
        val cleanOld = oldCategory.trim()
        val cleanNew = newCategory.trim()
        if (cleanOld.isBlank() || cleanNew.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = decodeStringList(prefs[Keys.CUSTOM_MACRO_CATEGORIES])
                .map { if (it.equals(cleanOld, ignoreCase = true)) cleanNew else it }
                .distinctBy { it.lowercase() }
            prefs[Keys.CUSTOM_MACRO_CATEGORIES] = encodeStringList(current)
            prefs[Keys.CONFIG_CLIENT_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun deleteCustomMacroCategory(category: String) {
        val clean = category.trim()
        if (clean.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = decodeStringList(prefs[Keys.CUSTOM_MACRO_CATEGORIES])
                .filterNot { it.equals(clean, ignoreCase = true) }
            prefs[Keys.CUSTOM_MACRO_CATEGORIES] = encodeStringList(current)
            prefs[Keys.CONFIG_CLIENT_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    companion object {
        private fun decodeStringList(raw: String?): List<String> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val item = arr.optString(i).trim()
                        if (item.isNotBlank()) add(item)
                    }
                }
            }.getOrDefault(emptyList())
        }

        private fun encodeStringList(items: List<String>): String {
            val arr = JSONArray()
            items.distinct().forEach { arr.put(it) }
            return arr.toString()
        }

        fun sanitizeUsername(raw: String): String =
            raw.trim()
                .removePrefix("@")
                .replace(Regex("\\s+"), "_")
                .filter { it.isLetterOrDigit() || it == '_' || it == '.' || it == '-' }
                .take(24)

        fun detectProviderFromKey(key: String): AiProvider? {
            val trimmed = key.trim()
            return when {
                trimmed.startsWith("AIza") -> AiProvider.GEMINI
                trimmed.startsWith("sk-proj-") || trimmed.startsWith("sk-") -> AiProvider.OPENAI
                else -> null
            }
        }
    }
}

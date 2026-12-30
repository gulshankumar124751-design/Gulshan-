package com.example.data.local

import android.content.Context
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.SortOption
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private val Context.galleryDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "my_gallery_prefs"
)

data class GalleryPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val sortOption: SortOption = SortOption.DATE_DESC,
    val gridColumns: Int = 3,
    val videoAutoplay: Boolean = true,
    val showFilenames: Boolean = false,
    val hasVaultPin: Boolean = false
)

class PreferencesManager(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SORT_OPTION = stringPreferencesKey("sort_option")
        val GRID_COLUMNS = intPreferencesKey("grid_columns")
        val VIDEO_AUTOPLAY = booleanPreferencesKey("video_autoplay")
        val SHOW_FILENAMES = booleanPreferencesKey("show_filenames")
        val VAULT_PIN_HASH = stringPreferencesKey("vault_pin_hash")
        val VAULT_PIN_SALT = stringPreferencesKey("vault_pin_salt")
    }

    val preferencesFlow: Flow<GalleryPreferences> = context.galleryDataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let { name ->
            runCatching { ThemeMode.valueOf(name) }.getOrNull()
        } ?: ThemeMode.DARK

        val sort = prefs[Keys.SORT_OPTION]?.let { name ->
            runCatching { SortOption.valueOf(name) }.getOrNull()
        } ?: SortOption.DATE_DESC

        GalleryPreferences(
            themeMode = theme,
            sortOption = sort,
            gridColumns = (prefs[Keys.GRID_COLUMNS] ?: 3).coerceIn(2, 5),
            videoAutoplay = prefs[Keys.VIDEO_AUTOPLAY] ?: true,
            showFilenames = prefs[Keys.SHOW_FILENAMES] ?: false,
            hasVaultPin = !prefs[Keys.VAULT_PIN_HASH].isNullOrEmpty()
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.galleryDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setSortOption(option: SortOption) {
        context.galleryDataStore.edit { it[Keys.SORT_OPTION] = option.name }
    }

    suspend fun setGridColumns(columns: Int) {
        context.galleryDataStore.edit { it[Keys.GRID_COLUMNS] = columns.coerceIn(2, 5) }
    }

    suspend fun setVideoAutoplay(enabled: Boolean) {
        context.galleryDataStore.edit { it[Keys.VIDEO_AUTOPLAY] = enabled }
    }

    suspend fun setShowFilenames(show: Boolean) {
        context.galleryDataStore.edit { it[Keys.SHOW_FILENAMES] = show }
    }

    suspend fun setVaultPin(pin: String) {
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        val hash = hashPin(pin, salt)
        context.galleryDataStore.edit {
            it[Keys.VAULT_PIN_SALT] = Base64.encodeToString(salt, Base64.NO_WRAP)
            it[Keys.VAULT_PIN_HASH] = Base64.encodeToString(hash, Base64.NO_WRAP)
        }
    }

    suspend fun verifyVaultPin(pin: String): Boolean {
        val prefs = context.galleryDataStore.data.first()
        val saltB64 = prefs[Keys.VAULT_PIN_SALT] ?: return false
        val expectedHashB64 = prefs[Keys.VAULT_PIN_HASH] ?: return false
        val salt = Base64.decode(saltB64, Base64.NO_WRAP)
        val expectedHash = Base64.decode(expectedHashB64, Base64.NO_WRAP)
        val actualHash = hashPin(pin, salt)
        return actualHash.contentEquals(expectedHash)
    }

    suspend fun clearVaultPin() {
        context.galleryDataStore.edit {
            it.remove(Keys.VAULT_PIN_SALT)
            it.remove(Keys.VAULT_PIN_HASH)
        }
    }

    private fun hashPin(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 12000, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return factory.generateSecret(spec).encoded
    }
}

package pt.ceu.app.data.prefs

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import pt.ceu.app.BuildConfig

/**
 * Stores the Windy key entered by the user in EncryptedSharedPreferences.
 * If there is none, falls back to the one from local.properties (BuildConfig), useful in development.
 */
@Singleton
class ApiKeyStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val userKey = MutableStateFlow<String?>(null)
    private val loadMutex = Mutex()
    @Volatile private var loaded = false

    private val prefs: SharedPreferences by lazy { createPrefs() }

    /** Effective key (user → BuildConfig → null). */
    val windyKey: Flow<String?> = userKey
        .onStart { ensureLoaded() }
        .map { it.orBuildConfigKey() }

    val hasUserKey: Flow<Boolean> = userKey
        .onStart { ensureLoaded() }
        .map { !it.isNullOrBlank() }

    suspend fun currentWindyKey(): String? {
        ensureLoaded()
        return userKey.value.orBuildConfigKey()
    }

    suspend fun setWindyKey(key: String?) {
        ensureLoaded()
        val clean = key?.trim()?.takeIf { it.isNotEmpty() }
        withContext(Dispatchers.IO) {
            prefs.edit().apply {
                if (clean == null) remove(KEY_WINDY) else putString(KEY_WINDY, clean)
            }.apply()
        }
        userKey.value = clean
    }

    private suspend fun ensureLoaded() {
        if (loaded) return
        loadMutex.withLock {
            if (loaded) return
            userKey.value = withContext(Dispatchers.IO) { prefs.getString(KEY_WINDY, null) }
            loaded = true
        }
    }

    private fun String?.orBuildConfigKey(): String? =
        this?.takeIf { it.isNotBlank() } ?: BuildConfig.WINDY_API_KEY.takeIf { it.isNotBlank() }

    private fun createPrefs(): SharedPreferences {
        fun build(): SharedPreferences {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            return EncryptedSharedPreferences.create(
                context,
                FILE_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        }
        return try {
            build()
        } catch (e: Exception) {
            // Corrupted keystore (happens after restores/updates on some manufacturers' devices):
            // delete the file and recreate it. The user will have to enter the key again.
            Log.w(TAG, "EncryptedSharedPreferences inválidas; a recriar", e)
            context.deleteSharedPreferences(FILE_NAME)
            build()
        }
    }

    private companion object {
        const val TAG = "ApiKeyStore"
        const val FILE_NAME = "secure_keys"
        const val KEY_WINDY = "windy_api_key"
    }
}

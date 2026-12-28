package com.example

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "AppCheckInit"

// App Check contract keys defined by Firebase SDK and runtime harness.
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

sealed interface AppCheckState {
    data object Uninitialized : AppCheckState
    data class DebugReady(val tokenFromIntent: Boolean) : AppCheckState
    data object ReleaseReady : AppCheckState
    data class Failed(val reason: String) : AppCheckState
}

object AppCheckStatus {
    private val _state = MutableStateFlow<AppCheckState>(AppCheckState.Uninitialized)
    val state: StateFlow<AppCheckState> = _state.asStateFlow()

    internal fun update(newState: AppCheckState) {
        _state.value = newState
    }
}

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        // 1. Ensure FirebaseApp is initialized before configuring App Check
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        if (BuildConfig.DEBUG) {
            // 2. Debug: Read debug token from launch Intent extra
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)

            if (!debugToken.isNullOrEmpty()) {
                val persistenceKey = FirebaseApp.getInstance().persistenceKey
                val prefs = context.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                // CRITICAL: Use synchronous commit() so the secret is persisted before
                // DebugAppCheckProviderFactory initializes and reads it.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                Log.d(TAG, "App Check debug secret configured successfully.")
            } else {
                Log.w(TAG, "No debug token found in Intent extra.")
            }

            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            AppCheckStatus.update(AppCheckState.DebugReady(tokenFromIntent = !debugToken.isNullOrEmpty()))
            Log.d(TAG, "DebugAppCheckProviderFactory installed.")
        } else {
            // 3. Release: Look up recaptcha_site_key safely without throwing Resources.NotFoundException
            val resId = context.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", context.packageName)
            if (resId != 0) {
                val siteKey = context.getString(resId)
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    AppCheckStatus.update(AppCheckState.ReleaseReady)
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                } else {
                    val reason = "recaptcha_site_key resource string is blank."
                    Log.e(TAG, reason)
                    AppCheckStatus.update(AppCheckState.Failed(reason))
                }
            } else {
                val reason = "recaptcha_site_key string resource not found in package."
                Log.e(TAG, reason)
                AppCheckStatus.update(AppCheckState.Failed(reason))
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
        AppCheckStatus.update(
            AppCheckState.Failed(e.localizedMessage ?: "App Check initialization failed.")
        )
    }
}

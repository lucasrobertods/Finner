package com.lrds.finner.core.i18n

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

enum class AppLanguageOption(val languageTag: String?) {
    SYSTEM(null),
    ENGLISH("en"),
    PORTUGUESE_BRAZIL("pt-BR");

    companion object {
        fun fromLanguageTag(tag: String?): AppLanguageOption {
            if (tag.isNullOrBlank()) return SYSTEM
            val normalized = tag.replace('_', '-').lowercase(Locale.ROOT)
            return when {
                normalized.startsWith("pt") -> PORTUGUESE_BRAZIL
                normalized.startsWith("en") -> ENGLISH
                else -> SYSTEM
            }
        }
    }
}

object AppLocaleManager {
    private const val PREFS_NAME = "finner_locale_prefs"
    private const val KEY_LANGUAGE_TAG = "app_language_tag"

    fun getCurrentLanguageOption(context: Context): AppLanguageOption {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            val appLocales = localeManager?.applicationLocales
            if (appLocales != null && !appLocales.isEmpty) {
                return AppLanguageOption.fromLanguageTag(appLocales[0].toLanguageTag())
            }
            return AppLanguageOption.SYSTEM
        }
        val savedTag = context
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANGUAGE_TAG, null)
        return AppLanguageOption.fromLanguageTag(savedTag)
    }

    fun setApplicationLanguage(context: Context, option: AppLanguageOption) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            localeManager?.applicationLocales = if (option.languageTag != null) {
                LocaleList.forLanguageTags(option.languageTag)
            } else {
                LocaleList.getEmptyLocaleList()
            }
            return
        }

        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .apply {
                if (option.languageTag != null) {
                    putString(KEY_LANGUAGE_TAG, option.languageTag)
                } else {
                    remove(KEY_LANGUAGE_TAG)
                }
            }
            .apply()

        context.findActivity()?.recreate()
    }

    fun wrapContext(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return base
        }
        val savedTag = base
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANGUAGE_TAG, null)
            ?.takeIf { it.isNotBlank() }
            ?: return base

        val locale = Locale.forLanguageTag(savedTag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocales(LocaleList(locale))
        return base.createConfigurationContext(config)
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}

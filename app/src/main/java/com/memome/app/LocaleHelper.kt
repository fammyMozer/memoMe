package com.memome.app

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * App language chosen inside memoMe: follow the phone, Hebrew or English.
 * The choice also sets the screen direction (right-to-left for Hebrew).
 */
object LocaleHelper {
    const val SYSTEM = "system"
    const val HEBREW = "he"
    const val ENGLISH = "en"

    private const val PREFS = "memome_prefs"
    private const val KEY = "language"

    fun get(ctx: Context): String =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, SYSTEM) ?: SYSTEM

    fun set(ctx: Context, language: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, language).commit()
    }

    /**
     * The configuration to apply on top of an Activity, or null to follow the phone.
     * Applied with applyOverrideConfiguration, which keeps the Activity's own context
     * (so the keyboard keeps working when moving between text fields).
     */
    fun overrideConfiguration(base: Context): Configuration? {
        val language = get(base)
        if (language == SYSTEM) return null
        val locale = Locale(language)
        Locale.setDefault(locale)
        val config = Configuration()
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return config
    }

    /** Wraps a non-screen context (notifications) so its texts follow the chosen language. */
    fun wrap(base: Context): Context {
        val language = get(base)
        if (language == SYSTEM) {
            val phoneLocales = base.resources.configuration.locales
            if (!phoneLocales.isEmpty) Locale.setDefault(phoneLocales.get(0))
            return base
        }
        val locale = Locale(language)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }
}

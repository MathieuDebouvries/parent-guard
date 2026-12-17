package com.parentguard.app.util

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

/**
 * Changement de langue in-app, indépendant de la langue du système.
 *
 * S'appuie sur les « per-app languages » d'AndroidX AppCompat : sous Android 13+
 * la préférence est gérée par le système (visible dans Paramètres > Langues de
 * l'app) ; sous Android 13 AppCompat la reproduit et recrée les activités.
 *
 * Langues disponibles déclarées dans res/xml/locales_config.xml.
 */
object LocaleManager {

    /** Langues proposées dans le sélecteur (tag BCP-47 -> nom affiché dans sa propre langue). */
    val SUPPORTED: List<Pair<String, String>> = listOf(
        "fr" to "Français",
        "en" to "English",
    )

    /** Applique la langue (ex. "fr", "en"). Chaîne vide = suivre le système. */
    fun setLanguage(tag: String) {
        val locales =
            if (tag.isBlank()) LocaleListCompat.getEmptyLocaleList()
            else LocaleListCompat.forLanguageTags(tag)
        AppCompatDelegate.setApplicationLocales(locales)
    }

    /** Tag de la langue active ("fr", "en"…) ou chaîne vide si on suit le système. */
    fun currentTag(): String {
        val locales = AppCompatDelegate.getApplicationLocales()
        return if (locales.isEmpty) "" else locales[0]?.language ?: ""
    }
}

package dev.nasmount

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * Idioma do app, escolhido no botao da tela inicial: "pt" (Portugues do Brasil, padrao) ou "en".
 * Funciona em qualquer versao (Android 12+), sem depender do seletor de idioma por app do sistema.
 */
object Lang {
    private const val PREFS = "nasmount"
    private const val KEY = "lang"
    const val PT = "pt"
    const val EN = "en"

    fun get(ctx: Context): String =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, PT) ?: PT

    fun set(ctx: Context, lang: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, lang).commit()
    }

    fun toggle(ctx: Context) = set(ctx, if (get(ctx) == PT) EN else PT)

    /** contexto com o idioma escolhido (usado no attachBaseContext das telas) */
    fun wrap(base: Context): Context {
        val locale = if (get(base) == EN) Locale.ENGLISH else Locale("pt", "BR")
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        return base.createConfigurationContext(config)
    }
}

package mk.bitola.bus.i18n

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/**
 * App language: follows the phone by default (Macedonian phones → Macedonian, anything else → English,
 * because `values/` is English), with an in-app override.
 *
 * Android 13+: the system's per-app language (also shown in Settings → Apps → Bitola Bus → Language),
 * which applies to activities, services and widgets automatically.
 * Older: a saved tag that [wrap] applies to each Activity/Service/receiver context.
 */
object AppLanguage {
    private const val PREFS = "app_language"
    private const val KEY = "tag"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** True when the UI is Macedonian; every other language uses the English strings + Latin names. */
    fun isMacedonian(ctx: Context): Boolean = isMacedonian(ctx.resources.configuration)

    fun isMacedonian(config: Configuration): Boolean = config.locales[0].language == "mk"

    /** Switch to the other language (explicit choice, overrides the phone setting). */
    fun toggle(activity: Activity) = set(activity, if (isMacedonian(activity)) "en" else "mk")

    fun set(activity: Activity, tag: String) {
        if (Build.VERSION.SDK_INT >= 33) {
            // The system persists it and recreates the activity with the new locale.
            activity.getSystemService(LocaleManager::class.java).applicationLocales =
                if (tag.isEmpty()) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
        } else {
            prefs(activity).edit().putString(KEY, tag).commit()
            activity.recreate()
        }
    }

    /** Pre-13 only: returns [base] with the saved language applied (no-op on 13+ or when following the phone). */
    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= 33) return base
        val tag = prefs(base).getString(KEY, "").orEmpty()
        if (tag.isEmpty()) return base
        val config = Configuration(base.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }
        return base.createConfigurationContext(config)
    }
}

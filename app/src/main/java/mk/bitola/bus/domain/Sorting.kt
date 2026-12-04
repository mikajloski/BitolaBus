package mk.bitola.bus.domain

import java.text.Collator
import java.util.Locale

/** Macedonian alphabetical order (А Б В Г Д Ѓ Е … Ј К … Џ Ш); plain String order puts Ѓ, Ј, Љ, Њ, Ќ, Џ before А. */
val MacedonianOrder: Comparator<String> = Collator.getInstance(Locale("mk", "MK"))
    .apply { strength = Collator.SECONDARY }
    .let { c -> Comparator { a: String, b: String -> c.compare(a, b) } }

package mk.bitola.bus.i18n

import java.text.Normalizer

/**
 * Macedonian Cyrillic → Latin, official romanization as used on road signs:
 * Јавор → Javor, Шехерезада → Šeherezada, Ѓорче → Gjorče, ЏАМИЈА → DŽAMIJA.
 * Non-Cyrillic characters pass through unchanged.
 */
private val CYR_TO_LAT = mapOf(
    'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'д' to "d", 'ѓ' to "gj", 'е' to "e", 'ж' to "ž",
    'з' to "z", 'ѕ' to "dz", 'и' to "i", 'ј' to "j", 'к' to "k", 'л' to "l", 'љ' to "lj", 'м' to "m",
    'н' to "n", 'њ' to "nj", 'о' to "o", 'п' to "p", 'р' to "r", 'с' to "s", 'т' to "t", 'ќ' to "kj",
    'у' to "u", 'ф' to "f", 'х' to "h", 'ц' to "c", 'ч' to "č", 'џ' to "dž", 'ш' to "š",
    // Serbian/Russian letters that occasionally appear in names
    'ђ' to "đ", 'ћ' to "ć", 'й' to "j", 'ы' to "y", 'э' to "e", 'ю' to "ju", 'я' to "ja", 'щ' to "šč", 'ъ' to "", 'ь' to "",
)

fun cyrToLatin(s: String): String {
    if (s.none { it in 'Ѐ'..'ӿ' }) return s
    val out = StringBuilder(s.length + 4)
    for (i in s.indices) {
        val c = s[i]
        val lat = CYR_TO_LAT[c.lowercaseChar()]
        when {
            lat == null -> out.append(c)
            !c.isUpperCase() -> out.append(lat)
            lat.length <= 1 -> out.append(lat.uppercase())
            else -> {
                // Digraphs: "ЉУБА" → "LJUBA" (all caps), "Љубов" → "Ljubov" (title case).
                val next = s.getOrNull(i + 1)
                val prev = s.getOrNull(i - 1)
                val allCaps = (next != null && next.isLetter() && next.isUpperCase()) ||
                    ((next == null || !next.isLetter()) && prev != null && prev.isLetter() && prev.isUpperCase())
                out.append(if (allCaps) lat.uppercase() else lat.replaceFirstChar { it.uppercase() })
            }
        }
    }
    return out.toString()
}

/**
 * Loose form for search: Latin, lower case, no accents, and sh/ch/zh/gj/kj folded, so
 * "sheherezada", "seherezada", "Šeherezada" and "Шехерезада" all match each other.
 */
fun searchFold(s: String): String {
    val latin = cyrToLatin(s).lowercase()
    val noAccents = Normalizer.normalize(latin, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
    return noAccents
        .replace("dz", "z").replace("sh", "s").replace("ch", "c").replace("zh", "z")
        .replace("gj", "g").replace("kj", "k").replace("đ", "d")
}

package app.depuis.creed

import app.depuis.model.Habit
import java.text.Normalizer

/** Ce qu'on arrête, pour choisir des textes qui s'y rapportent. */
enum class HabitTheme(val label: String, words: String) {
    // L'ordre compte : « fumer des joints » est du cannabis avant d'être du tabac.
    PORN("Pornographie, masturbation", "porn|masturb|branl|onan|\\bsexe?\\b|\\bnude"),
    DRUGS("Cannabis, drogues", "cannabis|\\bjoints?\\b|\\bshit\\b|\\bbeuh|\\bweed\\b|drogue|cocain|\\bpetards?\\b|protoxyde|tramadol|lyrica"),
    TOBACCO("Tabac, vape", "tabac|cigaret|clope|\\bfum|\\bvap|nicotine|chicha|\\bpuffs?\\b|\\bsnus"),
    ALCOHOL("Alcool", "alcool|\\bvins?\\b|\\bbieres?\\b|vodka|whisky|\\bboire\\b|apero"),
    GAMBLING("Jeux d'argent", "jeux? d.argent|\\bparis?\\b|\\bparier\\b|casino|poker|\\bloto\\b|grattage|\\bmiser?\\b"),
    SCREENS("Écrans, réseaux", "ecran|telephone|reseau|insta|tiktok|youtube|netflix|\\bseries?\\b|jeux? video|scroll|snap|facebook|twitter|internet|\\btele\\b|console"),
    ANGER("Colère", "colere|enerv|violen|\\bcrier\\b|\\bcris\\b|frapp|\\brage"),
    SPEECH("Insultes, médisance, mensonge", "insult|medis|mensong|mentir|gros mots|ragot|calomni|jurer|vulgar"),
    FOOD("Malbouffe, excès", "sucre|malbouffe|manger|grignot|fast.?food|junk|soda|nourriture|chocolat|bonbon|gourmand"),
    SLEEP("Se coucher tard", "sommeil|coucher|dormir|veiller|nuit blanche"),
    OTHER("Autre chose", "(?!)"),
    ;

    private val pattern = Regex(words)

    companion object {
        fun guess(name: String): HabitTheme {
            val plain = Normalizer.normalize(name, Normalizer.Form.NFD).replace(Regex("\\p{Mn}"), "").lowercase()
            return entries.firstOrNull { it.pattern.containsMatchIn(plain) } ?: OTHER
        }
    }
}

/** Thème choisi, sinon deviné d'après le nom. */
val Habit.habitTheme: HabitTheme
    get() = HabitTheme.entries.find { it.name == theme } ?: HabitTheme.guess(name)

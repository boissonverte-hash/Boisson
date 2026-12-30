"""Extrait les versets et hadiths cités par la version Noxchalla, sans rien recopier à la main.

Usage : python3 textes.py <quran_fr.json> <hadith.db> <sortie.json>

- quran_fr.json : paquet npm « quran-json » 3.1.2 (texte arabe uthmani et traduction française, CC BY-SA 4.0).
- hadith.db : paquet npm « hadith » 1.3.0 (texte arabe, MIT). La traduction française des hadiths est écrite ici.

Un extrait est donné par le début et la fin du passage. Le script échoue s'il ne figure pas dans le texte. En arabe, ces
repères sont comparés sans les signes de lecture, mais c'est toujours le texte de la source qui est copié.
"""
import json
import re
import sqlite3
import sys
import unicodedata

# (référence, extrait français, extrait arabe). Les extraits valent None quand le verset est cité en entier,
# sinon « début … fin ». Les versets de suite sont réunis.
CORAN = [
    ("2:153", None, None), ("2:168", None, None),
    ("2:195", "Et ne vous jetez pas … dans la destruction", "وَلَا تُلۡقُواْ … ٱلتَّهۡلُكَةِ"),
    ("2:286", "Allah n'impose … sa capacité", "لَا يُكَلِّفُ … وُسۡعَهَاۚ"),
    ("3:134", "qui dominent leur rage … aime les bienfaisants", "وَٱلۡكَٰظِمِينَ … ٱلۡمُحۡسِنِينَ"),
    ("3:135", None, None),
    ("3:159", "une fois que tu t'es décidé … Lui font confiance", "فَإِذَا عَزَمۡتَ … ٱلۡمُتَوَكِّلِينَ"),
    ("3:200", None, None), ("4:28", None, None),
    ("4:29", "Et ne vous tuez pas … Miséricordieux envers vous", "وَلَا تَقۡتُلُوٓاْ … رَحِيمٗا"),
    ("4:110", None, None), ("5:90", None, None), ("5:91", None, None), ("7:201", None, None),
    ("7:31", "Et mangez et buvez … commettent des excès", "وَكُلُواْ … ٱلۡمُسۡرِفِينَ"),
    ("9:105", "Oeuvrez, … et les croyants", "ٱعۡمَلُواْ … وَٱلۡمُؤۡمِنُونَۖ"),
    ("11:114", "Les bonnes œuvres … les mauvaises", "إِنَّ ٱلۡحَسَنَٰتِ … ٱلسَّيِّـَٔاتِۚ"),
    ("12:33", None, None),
    ("13:11", "En vérité, Allah ne modifie … en eux-mêmes", "إِنَّ ٱللَّهَ لَا يُغَيِّرُ … بِأَنفُسِهِمۡۗ"),
    ("17:26-27", None, None), ("17:32", None, None),
    ("17:34", "Et remplissez … des engagements", "وَأَوۡفُواْ … مَسۡـُٔولٗا"),
    ("17:36", None, None), ("18:23-24", None, None), ("23:1-3", None, None),
    ("24:30", None, None), ("25:47", None, None), ("25:63", None, None), ("25:67", None, None),
    ("25:70", None, None), ("25:72", None, None),
    ("29:45", "En vérité la Salât préserve … ce que vous faites", "إِنَّ ٱلصَّلَوٰةَ … تَصۡنَعُونَ"),
    ("29:69", None, None), ("33:70", None, None), ("36:65", None, None), ("39:53", None, None),
    ("40:19", None, None), ("41:34", None, None), ("42:37", None, None),
    ("49:11", "Qu'un groupe ne se raille pas … meilleurs qu'eux", "لَا يَسۡخَرۡ … خَيۡرٗا مِّنۡهُمۡ"),
    ("49:12", "Et n'espionnez pas … vous en aurez horreur", "وَلَا تَجَسَّسُواْ … فَكَرِهۡتُمُوهُۚ"),
    ("50:16", None, None), ("50:18", None, None), ("53:39-41", None, None),
    ("57:4", "Il est avec vous … ce que vous faites", "وَهُوَ مَعَكُمۡ … بَصِيرٞ"),
    ("59:18", None, None), ("61:2-3", None, None), ("62:10", None, None),
    ("65:3", "Et quiconque place … lui suffit", "وَمَن يَتَوَكَّلۡ … حَسۡبُهُۥٓۚ"),
    ("78:9-11", None, None), ("79:40-41", None, None), ("90:4", None, None), ("91:9-10", None, None),
    ("94:5-6", None, None), ("94:7-8", None, None), ("96:14", None, None), ("99:7", None, None),
    ("103:1-3", None, None),
]

# Ponctuation entre deux versets réunis, quand une virgule ne convient pas.
JOINTS = {"53:39-41": "{} ; {}. {}", "61:2-3": "{} ? {}", "91:9-10": "{}. {}", "94:5-6": "{}. {}", "103:1-3": "{} ! {}, {}"}
QUESTIONS = {"5:91", "96:14"}

# (recueil et numéro, français, extrait arabe). Tous « sahih » d'après la base.
HADITHS = [
    ("Sahih al-Bukhari, 5066",
     "Ô jeunes gens ! Que celui d'entre vous qui en a les moyens se marie : cela aide à baisser le regard et à "
     "préserver sa chasteté. Et que celui qui ne le peut pas jeûne : le jeûne sera pour lui une protection.", None),
    ("Sahih al-Bukhari, 6412",
     "Il y a deux bienfaits où beaucoup de gens sont perdants : la santé et le temps libre.", None),
    ("Sahih al-Bukhari, 6114",
     "L'homme fort n'est pas celui qui terrasse les autres. L'homme fort est celui qui se maîtrise dans la colère.",
     None),
    ("Sahih al-Bukhari, 6018", "Que celui qui croit en Allah et au Jour dernier dise du bien, ou qu'il se taise.",
     "وَمَنْ كَانَ يُؤْمِنُ بِاللَّهِ وَالْيَوْمِ الآخِرِ فَلْيَقُلْ … لِيَصْمُتْ"),
    ("Sahih al-Bukhari, 6464", "L'œuvre la plus aimée d'Allah est la plus régulière, même si elle est petite.",
     "وَأَنَّ أَحَبَّ … قَلَّ"),
    ("Sahih al-Bukhari, 1469",
     "Celui qui s'efforce d'être patient, Allah lui donne la patience. Et personne n'a reçu un don meilleur et "
     "plus vaste que la patience.", "وَمَنْ يَتَصَبَّرْ … الصَّبْرِ"),
    ("Sahih Muslim, 2664",
     "Attache-toi à ce qui t'est utile, demande l'aide d'Allah et ne baisse pas les bras.",
     "احْرِصْ … تَعْجِزْ"),
]


def letters(text):
    """Les lettres seules, et la position de chacune dans le texte d'origine."""
    kept = [(c, i) for i, c in enumerate(text) if c == " " or (unicodedata.category(c) == "Lo" and c != "ٱ")]
    return "".join(c for c, _ in kept), [i for _, i in kept]


def excerpt(text, wanted, where):
    """Retourne le passage tel quel, avec (…) là où le texte est coupé."""
    if wanted is None:
        return text
    first, last = (part.strip() for part in wanted.split("…"))
    if "\u0600" <= first[0] <= "\u06ff":
        plain, positions = letters(text)
        start = (" " + plain).find(" " + letters(first)[0])
        found = plain.find(letters(last)[0], start)
        if start >= 0 <= found:
            start, end = positions[start], positions[found + len(letters(last)[0]) - 1] + 1
            # On garde les signes portés par la dernière lettre, et l'alif de liaison du premier mot.
            end = (text + " ").find(" ", end)
            start = text.rfind(" ", 0, start) + 1
        else:
            start = end = -1
    else:
        start = text.find(first)
        end = text.find(last, start)
        end = end + len(last) if end >= 0 else -1
    if start < 0 or end < 0:
        raise SystemExit(f"Extrait introuvable : {where} « {wanted} »")
    before = "(…) " if text[:start].strip(" «»۞") else ""
    after = " (…)" if text[end:].strip(" .»") else ""
    return before + text[start:end] + after


def french(text):
    """Ponctuation, accents et ligatures seulement : la traduction reste celle de la source."""
    for wrong, right in (("Oeuvrez", "Œuvrez"), ("'", "’"), ("Ecartez", "Écartez"), ("A côté", "À côté"),
                         (" - ", " – "), ("(les obligations,) car", "(les obligations), car")):
        text = text.replace(wrong, right)
    text = re.sub(r"\bO (?=les|gens|enfants|mon|vous|Mes)", "Ô ", text).strip()
    if text.count("«") != text.count("»"):
        text = text.replace("«", "").replace("»", "").strip()
    text = re.sub(r"\s*([:;!?»])", "\u00a0\\1", text)
    text = re.sub(r"«\s*", "«\u00a0", text)
    if text[0].islower():
        text = "(…) " + text
    return text if text[-1] in ".!?)»" else text + "."


def main(quran_path, hadith_path, out_path):
    quran = {s["id"]: s for s in json.load(open(quran_path, encoding="utf-8"))}
    texts = []
    for ref, fr, ar in CORAN:
        surah, verses = ref.split(":")
        first, _, last = verses.partition("-")
        chosen = [v for v in quran[int(surah)]["verses"] if int(first) <= v["id"] <= int(last or first)]
        assert len(chosen) == int(last or first) - int(first) + 1, ref
        arabic = " ".join(v["text"] for v in chosen).replace("۞", "")
        parts = [v["translation"].strip() for v in chosen]
        translated = JOINTS[ref].format(*parts) if ref in JOINTS else ", ".join(parts)
        if ref in QUESTIONS:
            translated += " ?"
        texts.append({
            "id": ref,
            "source": f"Coran {ref}, {quran[int(surah)]['transliteration']}".replace("'", "’").replace("Shuraa", "Shura"),
            "arabic": excerpt(arabic, ar, ref),
            "french": french(excerpt(translated, fr, ref)),
        })

    base = sqlite3.connect(f"file:{hadith_path}?mode=ro", uri=True)
    english = base.execute("select c0, c7, c8 from hadith_en_content").fetchall()
    for ref, fr, ar in HADITHS:
        urn = next(u for u, grade, r in english if re.match(re.escape(ref) + r"( a)?\s*\n", r or "") and "Sahih" in grade)
        (arabic,) = base.execute("select c7 from hadith_content where c0 = ?", (urn,)).fetchone()
        arabic = re.sub(r"\s+", " ", re.sub("<[^>]+>", "", arabic)).replace("\u200f", "").strip()
        texts.append({
            "id": ref.replace("Sahih al-Bukhari, ", "bukhari-").replace("Sahih Muslim, ", "muslim-"),
            "source": "Hadith, " + ref.replace("al-Bukhari", "al-Boukhari"),
            "arabic": excerpt(arabic, ar, ref),
            "french": french(fr),
        })
    with open(out_path, "w", encoding="utf-8") as out:
        json.dump(texts, out, ensure_ascii=False, indent=1)
        out.write("\n")


if __name__ == "__main__":
    main(*sys.argv[1:])

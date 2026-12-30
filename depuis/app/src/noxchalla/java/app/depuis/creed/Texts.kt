package app.depuis.creed

/**
 * Les textes des trois verrous. Règles suivies :
 * - la question d'honneur se pose avant l'acte, jamais après un écart ;
 * - chaque texte finit par une chose à faire ;
 * - la science dit ses limites, et rien n'est affirmé sans étude ;
 * - le Coran est la source principale, les hadiths (Boukhari et Muslim seulement) restent rares.
 */

private const val CODE = "Къонахалла, code d'honneur tchétchène, d'après ses versions publiées"
private const val PROVERB = "Proverbe tchétchène"
private const val DEPORTATION = "Déportation de 1944 : archives soviétiques et estimations d'historiens"

// Foi

private val generalFaith = listOf(
    Faith("96:14", "Il te voit, ici et maintenant. Lève-toi."),
    Faith("79:40-41", "Retiens-toi maintenant, pour Lui."),
    Faith("7:201", "Rappelle-toi, et dis : A'oudhou billahi mina ch-chaytani r-rajim."),
    Faith("2:153", "Fais tes ablutions, puis deux rak'at."),
    Faith("91:9-10", "Il s'agit de ton âme. Protège-la : change de pièce."),
    Faith("50:16", "Il sait ce que ton âme te souffle. Réponds-lui : Astaghfirullah."),
    Faith("13:11", "Change une seule chose, tout de suite : l'endroit où tu es."),
    Faith("57:4", "Tu n'es pas seul dans cette pièce."),
    Faith("29:69", "Lutte dix minutes, pour Lui."),
    Faith("bukhari-1469", "Force-toi à patienter. La patience vient à celui qui s'y efforce."),
    Faith("94:5-6", "C'est dur maintenant. La facilité vient avec. Tiens."),
    Faith("3:200", "Tiens encore un peu. Puis encore un peu."),
    Faith("29:45", "Lève-toi, fais tes ablutions et prie."),
)

private val themedFaith = mapOf(
    HabitTheme.PORN to listOf(
        Faith("24:30", "Baisse le regard : éteins l'écran et lève-toi."),
        Faith("17:32", "« N'approchez point » : éloigne-toi de ce qui t'y mène, à commencer par l'écran."),
        Faith("40:19", "Détourne les yeux, même quand personne d'autre ne le saura."),
        Faith("bukhari-5066", "Choisis un jour de jeûne cette semaine."),
        Faith("36:65", "Donne à tes mains autre chose à raconter."),
        Faith("12:33", "Youssouf a demandé de l'aide. Demande-la, toi aussi, avec tes mots."),
    ),
    HabitTheme.TOBACCO to listOf(
        Faith("2:195", "Ne te détruis pas de ta propre main. Jette la cigarette."),
        Faith("4:29", "Prends soin du corps qu'Il t'a confié. Sors respirer."),
        Faith("17:26-27", "Mets de côté le prix du paquet, et donnes-en une part."),
        Faith("2:168", "Choisis ce qui est pur : un fruit, un verre d'eau, un siwak."),
    ),
    HabitTheme.ALCOHOL to listOf(
        Faith("5:90", "« Écartez-vous en » : quitte le lieu, pas seulement le verre."),
        Faith("5:91", "Réponds à cette question à voix haute."),
        Faith("2:195", "Ne te détruis pas de ta propre main. Verse-le dans l'évier."),
    ),
    HabitTheme.DRUGS to listOf(
        Faith("2:195", "Ne te détruis pas de ta propre main. Débarrasse-t'en."),
        Faith("5:91", "Réponds à cette question à voix haute."),
        Faith("4:29", "Prends soin du corps qu'Il t'a confié. Sors marcher."),
        Faith("2:168", "Ne suis pas ce pas-là. Le suivant serait plus facile à faire."),
    ),
    HabitTheme.GAMBLING to listOf(
        Faith("5:90", "« Écartez-vous en » : ferme l'application, et supprime-la."),
        Faith("17:26-27", "Donne cette somme à quelqu'un qui en a besoin."),
        Faith("5:91", "Réponds à cette question à voix haute."),
        Faith("25:67", "Mets cette somme de côté, là où tu ne peux pas la jouer."),
    ),
    HabitTheme.SCREENS to listOf(
        Faith("103:1-3", "Ce temps ne reviendra pas. Fais une chose utile maintenant."),
        Faith("23:1-3", "Détourne-toi : ferme l'application."),
        Faith("59:18", "Qu'as-tu avancé pour demain ? Avance une chose, là."),
        Faith("bukhari-6412", "Il t'en reste. Utilise-le."),
        Faith("25:72", "Écarte-toi, sans regret."),
        Faith("17:36", "Donne à tes yeux quelque chose qui en vaille la peine."),
    ),
    HabitTheme.ANGER to listOf(
        Faith("3:134", "Domine-la, puis pardonne si tu le peux."),
        Faith("41:34", "Réponds par mieux que ce que tu as reçu."),
        Faith("bukhari-6114", "Sois fort : ne dis rien pendant une minute."),
        Faith("25:63", "Dis « paix », et éloigne-toi."),
        Faith("42:37", "Pardonne avant de répondre."),
    ),
    HabitTheme.SPEECH to listOf(
        Faith("50:18", "Tout s'inscrit. Tais-toi, ou dis du bien."),
        Faith("49:12", "Parle d'autre chose, ou défends l'absent."),
        Faith("33:70", "Dis la vérité, avec calme."),
        Faith("bukhari-6018", "Dis du bien, ou tais-toi."),
        Faith("49:11", "Il vaut peut-être mieux que toi. Retiens le mot."),
    ),
    HabitTheme.FOOD to listOf(
        Faith("7:31", "Arrête-toi avant d'être plein."),
        Faith("2:168", "Choisis ce qui est bon et pur : un fruit, de l'eau."),
        Faith("25:67", "Garde le juste milieu. Range le reste."),
    ),
    HabitTheme.SLEEP to listOf(
        Faith("78:9-11", "La nuit est faite pour ça. Éteins l'écran."),
        Faith("25:47", "Fais tes ablutions, puis couche-toi."),
    ),
)

private val tasksFaith = listOf(
    Faith("94:7-8", "Lève-toi et commence. Dis : Bismillah."),
    Faith("53:39-41", "Aucun effort n'est perdu. Fais le premier."),
    Faith("9:105", "Travaille comme quelqu'un qui est vu."),
    Faith("bukhari-6464", "Petit et régulier. Commence petit."),
    Faith("18:23-24", "Ne dis pas « demain ». Dis « in cha Allah », et commence."),
    Faith("99:7", "Même un tout petit début compte."),
    Faith("61:2-3", "Tu avais dit que tu le ferais. Fais-le."),
    Faith("3:159", "Tu t'es décidé. Confie-toi à Lui, et avance."),
    Faith("103:1-3", "Le temps passe. Prends ces cinq minutes."),
    Faith("90:4", "L'effort fait partie de la vie. Entre dedans."),
    Faith("muslim-2664", "Demande Son aide, puis fais ta part."),
    Faith("59:18", "Avance quelque chose pour demain."),
    Faith("17:34", "Tiens ton engagement, même en petit."),
    Faith("2:286", "Tu en es capable. Prends un seul morceau."),
    Faith("62:10", "Va, et cherche Sa grâce dans ce travail."),
    Faith("65:3", "Fais ce que tu peux. Il suffit pour le reste."),
)

/** Après un écart : la miséricorde, et rien d'autre. */
val mercy = listOf(
    Faith("39:53", "Reviens vers Lui maintenant. Fais tes ablutions et prie deux rak'at."),
    Faith("4:110", "Dis : Astaghfirullah. Puis repars."),
    Faith("11:114", "Fais une bonne action tout de suite, même petite."),
    Faith("3:135", "Demande pardon, et décide de ne pas y retourner."),
    Faith("25:70", "Ce qui compte, c'est ce que tu fais maintenant."),
    Faith("4:28", "Il connaît ta faiblesse. Reprends."),
)

/** Le verset du jour. Du Coran seulement. */
val daily = listOf(
    "13:11", "94:5-6", "2:153", "53:39-41", "79:40-41", "29:69", "103:1-3", "3:200", "96:14", "91:9-10", "99:7", "57:4",
    "2:286", "59:18", "7:201", "65:3", "50:16", "9:105", "90:4", "3:159", "94:7-8",
)

// Noxchalla

private val generalHonor = listOf(
    Honor(
        "Сий", "l'honneur, la dignité",
        "Est-ce digne d'un vrai Noxchi ?",
        "L'honneur et la dignité sont la plus grande richesse d'un qonax, l'homme d'honneur. Personne ne peut te les " +
            "prendre. Toi seul peux les céder, et ça se joue maintenant.",
        "Redresse-toi, et sors de la pièce où tu es.",
        CODE,
    ),
    Honor(
        "23 février 1944", "la déportation",
        "Regarde ce que tes ancêtres ont porté. Et toi, tu céderais ici ?",
        "Tout un peuple arraché à ses montagnes et entassé dans des wagons à bestiaux : environ 496 000 Tchétchènes et " +
            "Ingouches. Au moins un sur quatre en est mort. Ils ont tenu treize ans, puis ils sont rentrés. " +
            "Toi, on te demande de tenir dix minutes.",
        "Tiens dix minutes. Juste dix.",
        DEPORTATION,
    ),
    Honor(
        "Собар", "la patience, la maîtrise de soi",
        "Où est ta patience ?",
        "« Собар толаман лард ю » : la patience est le fondement de la victoire. Un qonax reste maître de lui " +
            "partout, toujours, quoi qu'il arrive. Donc aussi quand personne ne le voit.",
        "Respire lentement, trois fois, avant de faire quoi que ce soit.",
        "$PROVERB. $CODE",
    ),
    Honor(
        "Яхь", "rivaliser dans le bien",
        "Es-tu meilleur qu'hier ?",
        "Yah, c'est vouloir être parmi les meilleurs, dans le courage et les bonnes actions, sans écraser personne. " +
            "Aujourd'hui, ton rival, c'est l'homme que tu étais hier. Fais mieux que lui.",
        "Fais tout de suite une chose dont tu seras fier ce soir.",
        "Яхь, valeur du noxchalla",
    ),
    Honor(
        "Лам", "la montagne",
        "Vas-tu perdre ton âme pour aller plus vite ?",
        "« Сихалло са даьккхина, собаро лам баьккхина » : la hâte a coûté l'âme, la patience a pris la montagne. " +
            "L'envie exige une réponse tout de suite. Ne la lui donne pas.",
        "Dis non à voix haute, et change de pièce.",
        PROVERB,
    ),
    Honor(
        "Baïsangour de Benoï", "mort en 1861",
        "Il avait perdu un bras, un œil et une jambe. Et toi, que te manque-t-il ?",
        "Un bras et un œil en 1846, une jambe l'année suivante. Il n'a pas renoncé pour autant. " +
            "Toi, ton corps est entier. Sers-t'en pour autre chose.",
        "Lève-toi, et marche dehors cinq minutes.",
        "Guerre du Caucase, XIXe siècle",
    ),
    Honor(
        "БӀов", "la tour",
        "Que laisseras-tu debout ?",
        "Tes ancêtres ont bâti des tours qui tiennent encore après des siècles de neige et de guerres. " +
            "Chaque pierre porte celles d'au-dessus. Chaque jour où tu tiens est une pierre.",
        "Pose celle d'aujourd'hui : passe à ton plan.",
        "Tours vaïnakhes de Tchétchénie et d'Ingouchie",
    ),
)

private val selfControl = Honor(
    "Собар", "la patience, la maîtrise de soi",
    "Qui tient la barre quand tu n'es plus toi-même ?",
    "Un qonax reste maître de lui partout, toujours, quoi qu'il arrive. " +
        "Ce que tu t'apprêtes à prendre sert justement à perdre cette maîtrise.",
    "Débarrasse-t'en maintenant, puis appelle quelqu'un de confiance.",
    CODE,
)

private val themedHonor = mapOf(
    HabitTheme.PORN to listOf(
        Honor(
            "Сий", "l'honneur, la dignité",
            "Elle est la fille de quelqu'un. Tu regarderais quand même ?",
            "Pour un qonax, l'honneur d'une femme est sacré. Le code le dit clairement : jamais, en aucune circonstance, " +
                "il ne laisse une femme être offensée ou humiliée, ni par lui, ni par un autre.",
            "Ferme la page. Bloque le site si tu peux.",
            CODE,
        ),
        Honor(
            "Оьздангалла", "la noblesse de conduite",
            "Que fait un homme noble quand la porte est fermée ?",
            "La même chose que devant les siens. " +
                "Si tu refuses qu'on te voie faire quelque chose, tu connais déjà la réponse.",
            "Ouvre la porte. Va là où il y a quelqu'un.",
            "Оьздангалла, valeur du noxchalla",
        ),
    ),
    HabitTheme.TOBACCO to listOf(
        Honor(
            "Собар", "la patience, la maîtrise de soi",
            "Un homme libre obéit-il à une cigarette ?",
            "Un qonax reste maître de lui partout, toujours, quoi qu'il arrive. " +
                "Ni la peur ni la colère ne le commandent. Un paquet non plus.",
            "Jette-la, et bois un grand verre d'eau.",
            CODE,
        ),
    ),
    HabitTheme.ALCOHOL to listOf(selfControl),
    HabitTheme.DRUGS to listOf(selfControl),
    HabitTheme.GAMBLING to listOf(
        Honor(
            "Сий", "l'honneur, la dignité",
            "Ton travail vaut-il si peu ?",
            "Pour un qonax, travailler pour le bien des siens est un devoir aussi grand que les défendre. " +
                "Jouer, c'est confier au hasard ce que tes mains ont gagné.",
            "Ferme l'application. Mets la somme de côté pour ta famille.",
            CODE,
        ),
    ),
    HabitTheme.SCREENS to listOf(
        Honor(
            "БӀов", "la tour",
            "Combien de pierres as-tu posées aujourd'hui ?",
            "Les tiens ont bâti des tours de leurs mains, en pleine montagne. " +
                "Une heure d'écran ne laisse rien debout.",
            "Pose le téléphone dans une autre pièce, et fais une chose de tes mains.",
            "Tours vaïnakhes de Tchétchénie et d'Ingouchie",
        ),
    ),
    HabitTheme.ANGER to listOf(
        Honor(
            "Собар", "la patience, la maîtrise de soi",
            "Qui commande, toi ou ta colère ?",
            "« Сихалла сонталла, собар кхетам » : l'emportement est sottise, la patience est raison. " +
                "Un qonax ne laisse libre cours ni à la colère ni à la méchanceté.",
            "Tais-toi dix secondes, et desserre les poings.",
            "$PROVERB. $CODE",
        ),
        Honor(
            "КӀинхетам", "la compassion",
            "Es-tu assez fort pour ne pas répondre ?",
            "La compassion fait partie du noxchalla, comme le courage. " +
                "Frapper est facile. Se retenir demande de la force.",
            "Sors, et reviens quand tu es calme.",
            "КӀинхетам, valeur du noxchalla",
        ),
    ),
    HabitTheme.SPEECH to listOf(
        Honor(
            "Дош", "la parole",
            "Le dirais-tu devant lui ?",
            "Un qonax ne dit jamais d'un absent ce qu'il ne dirait pas en face.",
            "Garde-le pour toi, ou va le lui dire avec respect.",
            CODE,
        ),
        Honor(
            "Дош", "la parole",
            "Ta parole vaut-elle encore quelque chose ?",
            "Un qonax tient toujours la parole donnée. " +
                "Le proverbe le dit : ne parle pas sans réfléchir, mais une fois que tu as parlé, ne recule pas.",
            "Dis la vérité, même courte. Ou tais-toi.",
            "$PROVERB. $CODE",
        ),
    ),
    HabitTheme.FOOD to listOf(
        Honor(
            "Къонах", "l'homme d'honneur",
            "Es-tu au service de ton ventre ?",
            "Le code demande au qonax d'être modeste dans sa vie et dans sa maison. " +
                "Manger à sa faim, oui. Se laisser mener par elle, non.",
            "Bois un verre d'eau, et attends dix minutes.",
            CODE,
        ),
    ),
)

private val tasksHonor = listOf(
    Honor(
        "Дош", "la parole",
        "Tu as dit que tu le ferais.",
        "Un qonax tient toujours la parole donnée. Celle que tu te donnes compte aussi.",
        "Fais la première minute, rien de plus.",
        CODE,
    ),
    Honor(
        "Къонах", "l'homme d'honneur",
        "En temps de paix, voilà ton combat.",
        "Le code le dit : en temps de paix, travailler pour le bien de son pays est un devoir aussi grand que le défendre.",
        "Prépare devant toi ce qu'il te faut.",
        CODE,
    ),
    Honor(
        "Лам", "la montagne",
        "La montagne se prend pas à pas.",
        "« Сихалло са даьккхина, собаро лам баьккхина » : la hâte a coûté l'âme, la patience a pris la montagne.",
        "Fais un seul pas : le plus petit.",
        PROVERB,
    ),
    Honor(
        "1957", "le retour",
        "Ils ont tout recommencé. Toi, il te suffit de commencer.",
        "Après treize ans d'exil, beaucoup sont rentrés sans logement ni travail. Ils ont rebâti.",
        "Commence par le morceau le plus facile.",
        "Rétablissement de la république en janvier 1957, et récits du retour",
    ),
    Honor(
        "БӀов", "la tour",
        "Une tour commence par une pierre.",
        "Celles de tes ancêtres tiennent depuis des siècles. Aucune n'a été montée d'un seul geste.",
        "Pose la première.",
        "Tours vaïnakhes de Tchétchénie et d'Ingouchie",
    ),
    Honor(
        "Яхь", "rivaliser dans le bien",
        "Sois parmi les meilleurs, aujourd'hui.",
        "Yah, c'est rivaliser dans le courage et les bonnes actions, sans écraser personne.",
        "Avance pendant que d'autres remettent à demain.",
        "Яхь, valeur du noxchalla",
    ),
)

// Science

private val generalScience = listOf(
    Science(
        "Ton envie te ment sur sa durée.",
        "Des fumeurs en manque surestimaient la durée et la force de leurs envies à venir. " +
            "Elles n'ont pas continué à monter comme ils le pensaient.",
        "Étude sur le tabac. Pour une autre envie, c'est une extrapolation.",
        "Regarde l'heure. Donne-lui dix minutes pour redescendre.",
        "Sayette et al., 2005",
    ),
    Science(
        "Observe l'envie, sans lui obéir.",
        "Des étudiants entraînés à regarder l'envie monter et redescendre, sans la suivre, ont moins fumé la semaine suivante.",
        "Petite étude. Ils ne ressentaient pas moins d'envies : ils y cédaient moins.",
        "Cherche où tu la sens dans ton corps, et respire.",
        "Bowen et Marlatt, 2009, Psychology of Addictive Behaviors",
    ),
    Science(
        "Un plan précis bat la volonté.",
        "Décider d'avance « quand ça arrive, alors je fais ceci » aide nettement à tenir : 94 études le montrent. " +
            "Vouloir très fort, tout seul, change peu de choses.",
        "L'effet est plus modeste pour la nourriture et le sport.",
        "Applique ton plan. Si tu n'en as pas, décide-le maintenant.",
        "Gollwitzer et Sheeran, 2006. Webb et Sheeran, 2006",
    ),
    Science(
        "Le cerveau apprend ce que tu répètes.",
        "Une nouvelle habitude s'installe à force de répétitions : 66 jours en valeur médiane, de 18 à 254 selon les personnes.",
        "Étude sur des habitudes à prendre, pas sur des addictions.",
        "Remplace le geste, là, par celui de ton plan.",
        "Lally et al., 2010, European Journal of Social Psychology",
    ),
)

private val themedScience = mapOf(
    HabitTheme.PORN to listOf(
        Science(
            "Ton cerveau en veut plus, sans aimer plus.",
            "Chez 19 hommes dépendants au porno, une vidéo activait les mêmes régions du cerveau que la drogue chez un " +
                "toxicomane. Ils en avaient plus envie que les autres, sans y prendre plus de plaisir.",
            "Petite étude, sur des hommes très dépendants.",
            "Ce n'est pas du plaisir, c'est un réflexe. Coupe-le : éteins.",
            "Voon et al., 2014, PLoS ONE",
        ),
        Science(
            "Trois semaines sans, et tu choisis mieux.",
            "Des étudiants qui ont arrêté le porno trois semaines ont ensuite mieux résisté à une récompense immédiate " +
                "que ceux qui avaient renoncé à leur plat préféré.",
            "Étude sur des étudiants, sur une durée courte.",
            "Aujourd'hui compte dans ces trois semaines. Garde-le.",
            "Negash et al., 2016, Journal of Sex Research",
        ),
        Science(
            "Plus d'heures de porno, moins de matière grise.",
            "Chez 64 hommes, plus ils en regardaient par semaine, plus une zone de la récompense était petite, " +
                "et moins elle était reliée à celle qui sert à se contrôler.",
            "C'est un lien, pas une preuve : un cerveau déjà différent peut aussi pousser à en regarder plus.",
            "Ne nourris pas ce circuit. Sors de la pièce.",
            "Kühn et Gallinat, 2014, JAMA Psychiatry",
        ),
    ),
    HabitTheme.TOBACCO to listOf(
        Science(
            "Ton cerveau se répare.",
            "Après 6 à 12 semaines sans tabac, les récepteurs à la nicotine étaient revenus au niveau de ceux d'un non-fumeur.",
            "Mesuré chez 19 fumeurs.",
            "Une cigarette relance la demande. Laisse passer celle-ci.",
            "Cosgrove et al., 2009, Archives of General Psychiatry",
        ),
        Science(
            "Arrêter apaise. Fumer, non.",
            "Dans 26 études, ceux qui ont arrêté avaient ensuite moins d'anxiété, de dépression et de stress que ceux qui ont continué.",
            "Études d'observation : d'autres causes ont pu jouer.",
            "Le calme que tu cherches est après, pas dedans. Respire.",
            "Taylor et al., 2014, BMJ",
        ),
        Science(
            "Avant 40 ans, presque tout se rattrape.",
            "Arrêter avant 40 ans évite environ 90 % du surcroît de mortalité dû au tabac.",
            "Moyenne sur une population. Arrêter plus tard aide aussi.",
            "Ne reporte pas : c'est cette cigarette-là qui compte.",
            "Jha et al., 2013, New England Journal of Medicine",
        ),
    ),
    HabitTheme.ALCOHOL to listOf(
        Science(
            "Un mois sans, et ton corps le montre.",
            "Chez 94 buveurs réguliers, un mois d'arrêt a fait baisser la tension d'environ 6 % et la résistance à l'insuline " +
                "d'environ 26 %. Rien n'a changé chez ceux qui ont continué.",
            "Les groupes n'étaient pas tirés au sort.",
            "Sers-toi autre chose, dans un autre verre.",
            "Mehta et al., 2018, BMJ Open",
        ),
        Science(
            "Dès un ou deux verres par jour, le cerveau est plus petit.",
            "Sur 36 678 adultes, plus la consommation montait, plus le volume du cerveau baissait.",
            "C'est un lien, pas une preuve de cause.",
            "Pose le verre. Sors de là.",
            "Daviet et al., 2022, Nature Communications",
        ),
    ),
    HabitTheme.DRUGS to listOf(
        Science(
            "Un mois sans, et ta mémoire revient.",
            "Des jeunes de 16 à 25 ans, tirés au sort, ont arrêté le cannabis un mois. " +
                "Leur mémoire des mots s'est améliorée, surtout dès la première semaine.",
            "88 participants, cannabis seulement.",
            "Protège cette semaine. Laisse passer celle-ci.",
            "Schuster et al., 2018, Journal of Clinical Psychiatry",
        ),
        Science(
            "Ton cerveau s'en remet.",
            "Fumer chaque jour avait réduit les récepteurs au cannabis. Après environ quatre semaines d'arrêt, " +
                "ils étaient revenus à la normale.",
            "14 personnes seulement ont passé le second examen.",
            "Chaque jour compte pour cette remise à zéro. Garde celui-ci.",
            "Hirvonen et al., 2012, Molecular Psychiatry",
        ),
    ),
    HabitTheme.GAMBLING to listOf(
        Science(
            "« Presque gagné » est un piège.",
            "Une perte qui ressemble à un gain active les circuits du gain, et donne envie de rejouer. C'est pourtant une perte.",
            "Mesuré sur un jeu de machine à sous, en laboratoire.",
            "Compte ce que tu as perdu ce mois-ci. Puis ferme.",
            "Clark et al., 2009, Neuron",
        ),
        Science(
            "La machine fête tes pertes.",
            "Quand la machine rend moins que la mise avec des lumières et du son, le corps réagit presque comme pour un vrai gain.",
            "40 joueurs débutants, sur une machine à sous.",
            "Coupe le son, coupe l'écran, lève-toi.",
            "Dixon et al., 2010, Addiction",
        ),
    ),
    HabitTheme.SCREENS to listOf(
        Science(
            "Deux semaines sans Internet mobile, et l'attention remonte.",
            "Sur 467 adultes, l'attention, le moral et la santé mentale se sont améliorés. " +
                "91 % allaient mieux sur au moins un des trois.",
            "Les volontaires étaient déjà motivés à réduire.",
            "Coupe les données mobiles pour une heure.",
            "Castelo et al., 2025, PNAS Nexus",
        ),
        Science(
            "Trente minutes par jour suffisent.",
            "143 étudiants : limiter les réseaux à une demi-heure par jour pendant trois semaines a réduit la solitude et la déprime.",
            "Étudiants d'une seule université.",
            "Ferme maintenant, et garde tes minutes pour plus tard.",
            "Hunt et al., 2018, Journal of Social and Clinical Psychology",
        ),
    ),
    HabitTheme.ANGER to listOf(
        Science(
            "Se défouler ne calme pas.",
            "154 études : ce qui fait baisser le corps (respirer, se détendre) réduit nettement la colère. " +
                "Se défouler ou courir, non.",
            "C'est une moyenne : l'effet varie selon les personnes.",
            "Souffle deux fois plus longtemps que tu n'inspires, dix fois.",
            "Kjærvik et Bushman, 2024, Clinical Psychology Review",
        ),
    ),
    HabitTheme.SPEECH to listOf(
        Science(
            "Chaque mensonge rend le suivant plus facile.",
            "À force de mentir par intérêt, une zone du cerveau liée aux émotions réagit de moins en moins, et les mensonges grossissent.",
            "Jeu d'argent en laboratoire. Aucune étude équivalente trouvée pour l'insulte ou la médisance.",
            "Casse la suite ici : dis la vérité, ou rien.",
            "Garrett et al., 2016, Nature Neuroscience",
        ),
    ),
    HabitTheme.FOOD to listOf(
        Science(
            "Ce produit te fait manger plus que ta faim.",
            "Avec des produits ultra-transformés à volonté, 20 adultes ont mangé environ 500 calories de plus par jour qu'avec des plats simples.",
            "Deux semaines, à l'hôpital, avec peu de participants.",
            "Mange d'abord quelque chose de simple, puis décide.",
            "Hall et al., 2019, Cell Metabolism",
        ),
    ),
    HabitTheme.SLEEP to listOf(
        Science(
            "Tu ne sens pas à quel point tu es fatigué.",
            "Six heures par nuit pendant deux semaines abîment l'attention autant que jusqu'à deux nuits blanches. " +
                "Les personnes testées ne s'en rendaient presque pas compte.",
            "Petite étude en laboratoire. Les besoins varient.",
            "Éteins maintenant. Tu y gagnes demain.",
            "Van Dongen et al., 2003, Sleep",
        ),
        Science(
            "L'écran du soir retarde ton horloge.",
            "Lire quatre heures sur une tablette avant de dormir retardait l'endormissement et rendait moins alerte le lendemain.",
            "12 personnes, avec une lumière contrôlée. L'effet réel chez toi peut être plus faible.",
            "Pose l'écran hors de la chambre.",
            "Chang et al., 2015, PNAS",
        ),
    ),
)

private val tasksScience = listOf(
    Science(
        "Dis quand, où et comment.",
        "Vouloir ne suffit pas : renforcer beaucoup l'intention change peu les actes. " +
            "Fixer le moment et le lieu aide nettement, sur 94 études.",
        "Effet moyen, qui varie selon les objectifs.",
        "Dis à voix haute : « maintenant, ici, je commence par… »",
        "Webb et Sheeran, 2006. Gollwitzer et Sheeran, 2006",
    ),
    Science(
        "Tu as repoussé ? Pardonne-toi, et reprends.",
        "Parmi des étudiants qui avaient beaucoup repoussé leurs révisions, ceux qui se le sont pardonné ont moins " +
            "repoussé pour l'examen suivant.",
        "119 étudiants, une seule matière.",
        "Laisse hier. Commence maintenant.",
        "Wohl, Pychyl et Bennett, 2010, Personality and Individual Differences",
    ),
    Science(
        "Une tâche en suspens te prend la tête.",
        "Elle revient sans cesse à l'esprit et gêne le reste. Un plan précis suffit à calmer ces pensées, avant même de l'avoir faite.",
        "Expériences courtes, sur des étudiants.",
        "Décide le tout premier geste, et fais-le.",
        "Masicampo et Baumeister, 2011",
    ),
    Science(
        "Ce n'est pas de la paresse.",
        "On repousse surtout ce qui est désagréable, et ce dont le bénéfice est lointain.",
        "Ce sont des liens, tirés de plusieurs centaines d'études.",
        "Rends le début facile : cinq minutes, pas plus.",
        "Steel, 2007, Psychological Bulletin",
    ),
)

/** Les textes d'un verrou : ceux du thème, puis ceux qui valent pour toutes les envies. */
class Pool(val themed: List<Message>, val general: List<Message>) {
    val all: List<Message> get() = themed + general
}

fun urgePool(lock: Lock, theme: HabitTheme): Pool = when (lock) {
    Lock.FAITH -> Pool(themedFaith[theme].orEmpty(), generalFaith)
    Lock.HONOR -> Pool(themedHonor[theme].orEmpty(), generalHonor)
    Lock.SCIENCE -> Pool(themedScience[theme].orEmpty(), generalScience)
}

fun taskPool(lock: Lock): Pool = when (lock) {
    Lock.FAITH -> Pool(emptyList(), tasksFaith)
    Lock.HONOR -> Pool(emptyList(), tasksHonor)
    Lock.SCIENCE -> Pool(emptyList(), tasksScience)
}

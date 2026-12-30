package app.depuis.ui

/** Un choix de conception, ce que dit la recherche (limites comprises) et sa source. */
data class Study(val choice: String, val finding: String, val source: String)

/** Études communes aux trois versions. Chacune y ajoute les siennes dans `studies`. */
val commonStudies = listOf(
    Study(
        "Voir le temps écoulé",
        "Suivre ses progrès aide à atteindre ses objectifs. L'effet moyen, sur 138 études, est petit à moyen.",
        "Harkin et al., 2016, Psychological Bulletin",
    ),
    Study(
        "Compter le temps économisé",
        "Dépenser pour gagner du temps a rendu 60 adultes plus heureux que d'acheter un objet du même prix. " +
            "Que récupérer du temps en arrêtant une habitude ait le même effet est une extrapolation.",
        "Whillans et al., 2017, PNAS",
    ),
    Study(
        "Garder le total après un écart",
        "Montrer une série rompue décourage de continuer. L'effet faiblit quand la série peut être réparée. " +
            "L'app affiche donc aussi tes jours cumulés, qu'un écart n'efface pas.",
        "Silverman et Barasch, 2023, Journal of Consumer Research",
    ),
    Study(
        "Noter un écart sans reproche",
        "Après un premier écart, la culpabilité et l'idée d'avoir tout gâché favorisent la rechute. " +
            "À l'inverse, se traiter avec bienveillance après un échec augmente l'envie de progresser, " +
            "dans quatre expériences courtes.",
        "Larimer, Palmer et Marlatt, 1999, Alcohol Research & Health. " +
            "Breines et Chen, 2012, Personality and Social Psychology Bulletin",
    ),
    Study(
        "Le plan « quand…, alors je… »",
        "Lier d'avance une situation à une action aide à tenir ses intentions : effet moyen à grand sur 94 études, " +
            "plus modeste pour l'alimentation et le sport.",
        "Gollwitzer et Sheeran, 2006, Advances in Experimental Social Psychology",
    ),
    Study(
        "Une action plutôt qu'une interdiction",
        "Les plans du type « alors je ne le ferai pas » peuvent renforcer l'habitude visée. " +
            "Prévoir un remplacement n'a pas cet effet.",
        "Adriaanse et al., 2011, Personality and Social Psychology Bulletin",
    ),
    Study(
        "Le minuteur d'envie",
        "Des étudiants fumeurs entraînés à observer l'envie sans la suivre ont moins fumé la semaine suivante, " +
            "sans ressentir moins d'envies. Petite étude. La durée de trois minutes et la respiration guidée " +
            "sont des choix pratiques.",
        "Bowen et Marlatt, 2009, Psychology of Addictive Behaviors",
    ),
    Study(
        "Des paliers rapprochés au début",
        "L'effort augmente à l'approche d'un but. Résultat obtenu avec des cartes de fidélité, pas avec des addictions.",
        "Kivetz, Urminsky et Zheng, 2006, Journal of Marketing Research",
    ),
    Study(
        "Trois tâches par jour",
        "L'attention retient environ quatre éléments à la fois, et planifier beaucoup d'objectifs ensemble " +
            "affaiblit l'engagement. Le chiffre trois est un choix de l'app, pas un résultat d'étude.",
        "Cowan, 2001, Behavioral and Brain Sciences. Dalton et Spiller, 2012, Journal of Consumer Research",
    ),
    Study(
        "« Quand et où ? » pour chaque tâche",
        "Une tâche en suspens revient sans cesse à l'esprit. Un plan précis suffit à calmer ces pensées, " +
            "avant même de l'avoir faite.",
        "Masicampo et Baumeister, 2011, Journal of Personality and Social Psychology",
    ),
    Study(
        "Une liste du jour vide chaque matin",
        "Un nouveau départ dans le temps (semaine, mois, anniversaire) relance les bonnes résolutions. " +
            "L'appliquer à chaque matin est une extrapolation.",
        "Dai, Milkman et Riis, 2014, Management Science",
    ),
    Study(
        "Aucune promesse de « 21 jours »",
        "Installer une habitude prend de 18 à 254 jours selon les personnes (estimation), 66 en valeur médiane. " +
            "Rater une occasion n'a pas changé grand-chose.",
        "Lally et al., 2010, European Journal of Social Psychology",
    ),
)

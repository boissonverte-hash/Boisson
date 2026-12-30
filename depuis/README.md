# Depuis

App Android personnelle : voir depuis combien de temps on a arrêté quelque chose, et tenir une liste de tâches.
Tout reste dans le téléphone.

Elle existe en trois versions, qui s'installent côte à côte :

- **Depuis** : simple et sobre, sans points ni badges.
- **Depuis RPG** : les mêmes fonctions sous forme de jeu, avec un héros, des ennemis et des quêtes.
- **Noxchalla** : trois verrous entre l'envie et soi, la foi, le noxchalla et la science.

Projet indépendant du reste du dépôt.

## Ce qu'elles font

**Habitudes.** Un compteur par habitude, avec un prochain palier. « J'ai une envie » ouvre trois minutes de
respiration guidée avec ta raison et ton plan sous les yeux. « Noter un écart » relance le compteur, mais garde le
total des jours sans et la plus longue période.

**Tâches.** Trois tâches ouvertes conseillées pour aujourd'hui, le reste dans « Plus tard ». Ce qui n'est pas fait
y retourne le lendemain.

**Bilan.** « Tu as économisé 168 heures = 7 jours », à partir du temps que prenait chaque habitude, et des courbes sur
7 jours, 30 jours, 1 an ou depuis le début : temps économisé, envies et écarts, tâches faites. Un jour avec un écart ne
compte pas, et les nombres sont arrondis vers le bas.

**À propos.** Sauvegarde, confidentialité, et les études derrière chaque choix avec leurs limites
([études communes](app/src/main/java/app/depuis/ui/CommonStudies.kt),
[simple](app/src/simple/java/app/depuis/ui/Studies.kt), [RPG](app/src/rpg/java/app/depuis/ui/Studies.kt),
[Noxchalla](app/src/noxchalla/java/app/depuis/ui/Studies.kt)).

## Les règles du RPG

Elles tiennent dans [Adventure.kt](app/src/rpg/java/app/depuis/game/Adventure.kt). L'XP, le niveau et les médailles sont
calculés à partir des données suivies, sans compteur à part : annuler une action annule ce qu'elle a rapporté.

- Un jour sans écart rapporte 10 XP par ennemi, une envie vaincue 15, une quête 10.
- Trois quêtes et cinq envies par ennemi rapportent chaque jour, pas plus.
- Un écart ne coûte rien : la journée ne rapporte pas d'XP, c'est tout. L'ennemi ne reprend pas de vie.
- Aucune récompense au hasard : l'équipement et son niveau sont affichés d'avance.

## Les verrous de la version Noxchalla

« J'ai une envie » ouvre trois écrans qu'on ferme un par un, en gardant le doigt appuyé : un verset, une question
d'honneur, une étude. Viennent ensuite les trois minutes de respiration. « M'y mettre », sur une tâche, ouvre les mêmes
verrous avec d'autres textes, puis lance cinq minutes pour commencer.

Les textes dépendent du thème de l'habitude et changent à chaque fois. Ils sont dans
[Texts.kt](app/src/noxchalla/java/app/depuis/creed/Texts.kt). Règles suivies, vérifiées par `TextsTest` quand c'est
possible :

- Le Coran domine : partout, au moins quatre versets pour un hadith. Les hadiths viennent de Boukhari et Muslim.
- La question d'honneur se pose avant l'acte. Après un écart, seulement des versets sur la miséricorde.
- Chaque texte finit par une chose à faire, et chaque étude donne sa limite.
- Aucune étude solide ne montre que la masturbation seule abîme le cerveau : l'app ne le prétend pas.

L'onglet « Verrous » reçoit les noms de ses ancêtres et ses propres phrases, et permet de lire tous les textes. Un
widget pour l'écran d'accueil montre le verset du jour, sans rien de personnel, et mène droit aux verrous.

Les versets et hadiths de [textes.json](app/src/noxchalla/res/raw/textes.json) sont extraits, jamais retapés, par
[textes.py](outils/textes.py). Seule la traduction des hadiths est écrite dans ce script.

## Passer d'une version à l'autre

Chaque version a ses propres données. Pour les copier : « Exporter » dans l'une, « Restaurer » dans l'autre. Le fichier
est le même, et chaque version conserve sans l'afficher ce qui est propre aux autres : le héros, la lignée, les phrases.

## Confidentialité

- **Aucune permission**, donc pas d'accès à Internet : c'est Android qui bloque, pas une promesse du code.
  `PrivacyTest` échoue si une permission apparaît, même ajoutée par une bibliothèque.
- Pas de copie dans la sauvegarde Google ni de transfert automatique vers un autre appareil.
- L'export est chiffré par mot de passe (PBKDF2, 600 000 itérations, puis AES-256-GCM).
- Le contenu n'apparaît pas dans la liste des apps récentes (Android 13 et suivants), et le clavier reçoit la
  consigne de ne rien mémoriser. Le respecter dépend du clavier.
- Il n'y a pas de verrou propre à l'app : une personne qui a ton téléphone déverrouillé peut l'ouvrir.
- Dans le téléphone, les données sont protégées par le cloisonnement et le chiffrement d'Android, sans chiffrement
  supplémentaire.

**Désinstaller l'app efface tout.** Exporte avant de changer de téléphone.

## Compiler

Il faut le SDK Android (API 37) et un JDK 21. Android 8.0 au minimum sur le téléphone.

```sh
./gradlew test                                  # tests des trois versions
./gradlew testRpgDebugUnitTest -Pcaptures       # tests + images des écrans dans app/build/captures-rpg
./gradlew assembleRelease                       # app/build/outputs/apk/{simple,rpg,noxchalla}/release
```

La version `release` est signée si `keystore.properties` existe à côté de ce fichier. Ni lui ni la clé ne sont dans le
dépôt :

```properties
storeFile=depuis.jks
storePassword=…
keyAlias=depuis
keyPassword=…
```

Android n'accepte une mise à jour que si elle est signée avec la même clé. Sans elle, il faut exporter, désinstaller,
réinstaller, puis restaurer. Pense à augmenter `versionCode` à chaque nouvelle version.

## Organisation

| Dossier | Contenu |
| --- | --- |
| `src/main/…/model/` | Données et calculs, sans dépendance Android |
| `src/main/…/data/` | Fichier JSON local et sauvegarde chiffrée |
| `src/main/…/ui/` | Écrans et graphiques communs |
| `src/simple/` | Habillage et mots de la version simple |
| `src/rpg/` | Règles du jeu, écrans, [dessins](app/src/rpg/res/raw/sprites.txt) et polices de la version RPG |
| `src/noxchalla/` | Verrous, textes, images, polices et widget de la version Noxchalla |
| `outils/` | Extraction des versets et hadiths |

Chaque version fournit au code commun les mêmes éléments : `Wording`, `Page`, `PrimaryButton`, `TaskCheck`, `chartLook`…

Les polices Jersey 10, VT323, Spectral et Amiri sont sous licence SIL Open Font License 1.1. Amiri est réduite aux
caractères utiles. Les paysages et les neurones sont des images de synthèse, faites avec Blender pour cette app.
Les versets et leur traduction viennent de quran-json 3.1.2 (CC BY-SA 4.0), le texte arabe des hadiths
du paquet npm hadith 1.3.0.

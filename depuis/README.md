# Depuis

App Android personnelle : voir depuis combien de temps on a arrêté quelque chose, et tenir une liste de tâches.
Tout reste dans le téléphone.

Elle existe en deux versions, qui s'installent côte à côte :

- **Depuis** : simple et sobre, sans points ni badges.
- **Depuis RPG** : les mêmes fonctions sous forme de jeu, avec un héros, des ennemis et des quêtes.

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
[simple](app/src/simple/java/app/depuis/ui/Studies.kt), [RPG](app/src/rpg/java/app/depuis/ui/Studies.kt)).

## Les règles du RPG

Elles tiennent dans [Adventure.kt](app/src/rpg/java/app/depuis/game/Adventure.kt). L'XP, le niveau et les médailles sont
calculés à partir des données suivies, sans compteur à part : annuler une action annule ce qu'elle a rapporté.

- Un jour sans écart rapporte 10 XP par ennemi, une envie vaincue 15, une quête 10.
- Trois quêtes et cinq envies par ennemi rapportent chaque jour, pas plus.
- Un écart ne coûte rien : la journée ne rapporte pas d'XP, c'est tout. L'ennemi ne reprend pas de vie.
- Aucune récompense au hasard : l'équipement et son niveau sont affichés d'avance.

## Passer d'une version à l'autre

Chaque version a ses propres données. Pour les copier : « Exporter » dans l'une, « Restaurer » dans l'autre. Le fichier
est le même, et la version simple conserve le héros sans l'afficher.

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
./gradlew testSimpleDebugUnitTest testRpgDebugUnitTest   # tests
./gradlew testRpgDebugUnitTest -Pcaptures                # tests + images des écrans dans app/build/captures-rpg
./gradlew assembleRelease                                # app/build/outputs/apk/{simple,rpg}/release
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

Chaque version fournit au code commun les mêmes éléments : `Wording`, `Page`, `PrimaryButton`, `TaskCheck`, `chartLook`…

Les polices Jersey 10 et VT323 sont sous licence SIL Open Font License 1.1.

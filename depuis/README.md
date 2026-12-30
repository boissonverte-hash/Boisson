# Depuis

App Android personnelle : voir depuis combien de temps on a arrêté quelque chose, et tenir une liste de tâches.
Tout reste dans le téléphone.

Projet indépendant du reste du dépôt.

## Ce qu'elle fait

**Habitudes.** Un compteur par habitude, avec un prochain palier. « J'ai une envie » ouvre trois minutes de
respiration guidée avec ta raison et ton plan sous les yeux. « Noter un écart » relance le compteur, mais garde le
total des jours sans et la plus longue période.

**Tâches.** Trois tâches ouvertes conseillées pour aujourd'hui, le reste dans « Plus tard ». Ce qui n'est pas fait
y retourne le lendemain.

**À propos** (icône d'information). Sauvegarde, confidentialité, et les études derrière chaque choix avec leurs
limites ([Studies.kt](app/src/main/java/app/depuis/ui/Studies.kt)).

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
./gradlew testDebugUnitTest              # tests
./gradlew testDebugUnitTest -Pcaptures   # tests + images des écrans dans app/build/captures
./gradlew assembleRelease                # app/build/outputs/apk/release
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
| `model/` | Données et calculs, sans dépendance Android |
| `data/` | Fichier JSON local et sauvegarde chiffrée |
| `ui/` | Écrans Compose |

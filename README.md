# Carnet d'entraînement

App Android pour noter ses séances de muscu, de MMA et de course, et suivre ses pas, ses calories, son sommeil et sa récupération.

## Installer

1. Sur ton téléphone, ouvre la page [Releases](../../releases/latest) et télécharge **carnet.apk**.
2. Ouvre le fichier. Android demande d'autoriser l'installation depuis ton navigateur : accepte, puis installe.
3. Ouvre le carnet et règle ton profil et tes objectifs avec la roue crantée.

Pour mettre à jour, refais la même chose : tes données sont gardées. Ne désinstalle pas l'ancienne version, cela effacerait tout.

## Remplir les données automatiquement

Il faut **Android 14 ou plus récent** et une montre dont l'app partage ses données avec **Santé Connect**, par exemple Garmin Connect.

1. Dans l'app de ta montre, active le partage vers Santé Connect.
2. Dans le carnet, appuie sur **Actualiser** et accepte les accès demandés.

Selon la montre, le carnet lit les pas, les calories, le sommeil, la fréquence cardiaque de repos, la VFC, le poids et les courses. Avec Android 10 à 13, tout se saisit à la main.

## Tes données

- Elles sont stockées dans ton téléphone. L'app n'a pas l'autorisation d'accéder à Internet.
- Elle lit Santé Connect sans rien y modifier.
- Si la sauvegarde Google de ton téléphone est activée, Android peut inclure les données de l'app.
- **Paramètres > Sauvegarder** crée un fichier que tu gardes où tu veux. Fais-le de temps en temps, et avant de changer de téléphone.

Les calories sont des estimations. Le carnet ne remplace pas l'avis d'un professionnel de santé.

## Fabriquer l'app

Chaque changement sur la branche `main` lance la compilation. Deux secrets signent l'app : `CLE_B64` (fichier de signature en base64) et `MDP` (son mot de passe). Sans eux, le code est compilé mais rien n'est publié.

En local : `CLE=cle.p12 MDP=... ANDROID_HOME=... ./build.sh`

La police Prompt est distribuée sous licence SIL OFL 1.1 (`web/LICENCE-police-Prompt.txt`).

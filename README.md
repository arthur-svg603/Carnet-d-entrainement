# Carnet d'entraînement

App pour noter ses séances de muscu, de MMA et de course, et suivre ses pas, ses calories, son sommeil et sa récupération.

Deux versions : une app **Android** et une page web pour **iPhone**.

## Installer sur Android

1. Sur ton téléphone, ouvre la page [Releases](../../releases/latest) et télécharge **carnet.apk**.
2. Ouvre le fichier. Android demande d'autoriser l'installation depuis ton navigateur : accepte, puis installe.
3. Ouvre le carnet et suis le petit tutoriel. À la fin, accepte les accès demandés pour que tes mesures se remplissent toutes seules.
4. Règle ton profil et tes objectifs avec la roue crantée.

Pour mettre à jour, refais la même chose : tes données sont gardées. Ne désinstalle pas l'ancienne version, cela effacerait tout.

## Installer sur iPhone

Il faut **iOS 17.5 ou plus récent**.

1. Ouvre [arthur-svg603.github.io/Carnet-d-entrainement](https://arthur-svg603.github.io/Carnet-d-entrainement/) dans **Safari**.
2. Appuie sur **Partager** (le carré avec une flèche vers le haut), puis sur **Sur l'écran d'accueil** et **Ajouter**.
3. Ouvre **Carnet** depuis cette icône, et toujours depuis elle : ce qui est noté dans Safari ne se retrouve pas dans l'app.

Tout se saisit à la main : une page web ne peut pas lire Apple Santé. Elle marche sans réseau et se met à jour toute seule. **Retirer l'icône peut effacer tes données** : fais une sauvegarde avant, avec **Paramètres > Sauvegarder**.

## Remplir les données automatiquement (Android)

Il faut **Android 14 ou plus récent**, à jour.

**Sans montre :** accepte les accès demandés au premier lancement, surtout les pas. Si tu les as refusés, appuie sur **Actualiser**. Le téléphone compte alors tes pas tout seul, à partir de ce moment, quand tu l'as sur toi. Remplis ton profil et ton poids pour avoir aussi une estimation de tes calories.

**Avec une montre :**

1. Dans l'app de ta montre, active le partage vers **Santé Connect**.
2. Dans le carnet, appuie sur **Actualiser** et accepte les accès demandés.

Selon la montre, le carnet lit les pas, les calories, le sommeil, la fréquence cardiaque de repos, la VFC, le poids et les courses. Si aucune app ne donne tes pas, ou avec Android 10 à 13, le carnet lit lui-même le compteur du téléphone : il te demande l'accès à ton activité physique, puis relève tes pas quand tu l'ouvres. Ouvre-le chaque jour pour des totaux justes. Le reste se saisit alors à la main.

## Relier Garmin (Android, facultatif)

Garmin n'envoie pas tout à Santé Connect. Avec une clé personnelle gratuite, le carnet lit aussi le score de sommeil, la VFC et la fréquence cardiaque de repos.

1. Dans le carnet, ouvre la roue crantée, puis **Garmin (facultatif)**.
2. Appuie sur **Ouvrir la page de Garmin** et connecte-toi. Tu peux aussi ouvrir [cette page](https://connect.garmin.com/app/settings/personalApiToken) sur un ordinateur.
3. Choisis **Create Key**, lis les conditions, puis choisis une durée. Un an est le maximum.
4. Copie la clé, colle-la dans le carnet et appuie sur **Relier mon compte**.

Chacun crée sa propre clé : ne donne la tienne à personne. Garmin la réserve à un usage personnel et peut la supprimer si ses conditions ne sont pas respectées. Quand elle expire, crées-en une nouvelle et remplace-la.

Ce projet n'est ni réalisé ni approuvé par Garmin.

## Tes données

- Elles sont stockées dans ton téléphone. L'app n'a ni serveur, ni publicité, ni mesure d'audience.
- Elle ne contacte que Garmin, et seulement si tu ajoutes ta clé. La clé reste dans ton téléphone et n'est pas dans tes sauvegardes.
- Elle lit Santé Connect sans rien y modifier.
- Si la sauvegarde Google de ton téléphone est activée, Android peut inclure les données de l'app.
- **Paramètres > Sauvegarder** crée un fichier que tu gardes où tu veux. Fais-le de temps en temps, et avant de changer de téléphone.

Les calories sont des estimations. Le carnet ne remplace pas l'avis d'un professionnel de santé.

## Fabriquer l'app

Chaque changement sur la branche `main` lance la compilation et met en ligne la version iPhone (branche `gh-pages`). Deux secrets signent l'app : `CLE_B64` (fichier de signature en base64) et `MDP` (son mot de passe). Sans eux, le code est compilé mais rien n'est publié.

En local : `CLE=cle.p12 MDP=... ANDROID_HOME=... ./build.sh`

La police Prompt est distribuée sous licence SIL OFL 1.1 (`web/LICENCE-police-Prompt.txt`).

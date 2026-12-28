#!/usr/bin/env bash
# Fabrique carnet.apk. Demande : JDK 17+, python3, et ANDROID_HOME avec build-tools et platforms/android-35.
set -euo pipefail; cd "$(dirname "$0")"
BT=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1); JAR=$ANDROID_HOME/platforms/android-35/android.jar
: "${CLE:?chemin du fichier de signature}" "${MDP:?mot de passe de la signature}"
python3 prepare.py
rm -rf sortie; mkdir -p sortie/classes sortie/gen
"$BT/aapt2" compile --dir res -o sortie/res.zip
"$BT/aapt2" link -o sortie/base.apk -I "$JAR" --manifest AndroidManifest.xml -A assets --java sortie/gen \
  --version-code "${VERSION:-1}" --version-name "1.${VERSION:-1}" sortie/res.zip
javac -Xlint:all -source 17 -target 17 -classpath "$JAR" -d sortie/classes $(find app sortie/gen -name '*.java')
"$BT/d8" --release --lib "$JAR" --min-api 29 --output sortie $(find sortie/classes -name '*.class')
(cd sortie && zip -q -j base.apk classes.dex)
"$BT/zipalign" -f 4 sortie/base.apk sortie/aligne.apk
"$BT/apksigner" sign --ks "$CLE" --ks-pass env:MDP --out carnet.apk sortie/aligne.apk
"$BT/apksigner" verify --print-certs carnet.apk | head -1; ls -lh carnet.apk

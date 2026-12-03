# Lumo

Un lecteur vidéo et musique pour Android, sans publicité, de la famille WuOS.

- **Vidéos et musiques** du téléphone, rangées par dossier.
- **Lecture en fond** avec la notification et les boutons du casque.
- **Miniature** (image dans l'image) : la vidéo continue en petit quand on quitte l'appli.
- **En ligne** : coller un lien (vidéo, radio, flux HLS `.m3u8` ou DASH `.mpd`) ; les derniers liens restent sous la main.
- **Ouvrir un fichier** (bouton en haut) : n'importe quelle vidéo ou musique, même hors de la bibliothèque (clé USB, cloud…).
- **Ouvrir avec Lumo** depuis le gestionnaire de fichiers, une messagerie ou le navigateur. Android propose « Une seule fois » ou « Toujours » : « Toujours » fait de Lumo le lecteur par défaut. Pour revenir en arrière : Paramètres → Applications → Lumo → Ouvrir par défaut → Effacer les valeurs par défaut.

## Deux moteurs

Lumo lit avec **Media3 (ExoPlayer)** par défaut. Si un fichier ne passe pas
(format ou codec non pris en charge, piste audio ou vidéo illisible), il
bascule tout seul sur **libVLC** et l'écran affiche « Lu par libVLC ». Le
morceau suivant repart sur Media3.

## Thème

Thème nuit ou papier, ou celui de WuOS quand WuOS est installé (contrat
`content://app.wuos.look/look`, dégradé `bg2` compris).

## Construire

```
ANDROID_HOME=/chemin/vers/android-sdk ./gradlew testDebugUnitTest assembleDebug
```

Seule l'architecture `arm64-v8a` est incluse, pour garder l'APK léger
(environ 23 Mo, libVLC compris).

## Publication (GitHub Actions)

Chaque poussée sur `main` construit `Lumo.apk` signé et le publie en
release. Il faut trois secrets dans le dépôt (Settings → Secrets and
variables → Actions) :

| Secret | Contenu |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | le keystore encodé en base64 |
| `ANDROID_KEYSTORE_PASSWORD` | son mot de passe |
| `ANDROID_KEY_ALIAS` | l'alias de la clé |

Lumo a sa propre clé. Garder le keystore et son mot de passe hors du dépôt :
sans eux, les mises à jour ne pourraient plus s'installer par-dessus.

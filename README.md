# ParentGuard — Application Android de contrôle parental

Contrôle parental **bienveillant et transparent** : l'enfant sait que l'application est
installée. Projet natif **Kotlin + Jetpack Compose**.

> ⚠️ **État : squelette fonctionnel (scaffold).** La structure, l'UI, les services et les
> récepteurs sont en place et compilent. Les parties « système » (streaming audio,
> envoi réseau au parent, vraie carte) sont marquées `TODO` et restent à brancher.

---

## Fonctionnalités

| Domaine | Fichiers clés | État |
|---|---|---|
| 📍 Localisation GPS | `location/LocationForegroundService.kt` | Service avant-plan + FusedLocation câblés ; envoi au parent à faire |
| 🎧 Écoute transparente | `listen/ListenForegroundService.kt` | Notification visible + voyant micro ; capture/stream audio à faire |
| 📵 Blocage programmé | `schedule/*` | AlarmManager + écran de verrouillage ; horaires d'exemple |
| 🚫 Anti-désinstallation | `admin/*` | Device Admin (bloque la désinstallation tant qu'il est actif) |
| 📞 Répertoire | `ui/parent/ParentScreens.kt` | Liste d'exemple ; lecture réelle via `ContentResolver` à faire |
| 🆘 Bouton SOS | `sos/SosManager.kt`, `ui/child/ChildRoot.kt` | Vibration forte + notification ; alerte réseau au parent à faire |

Un seul APK, deux expériences : au premier lancement, on choisit **Parent** ou **Enfant**
(`ui/onboarding/RoleScreen.kt`), le rôle est mémorisé (`data/AppPrefs.kt`).

---

## Prérequis

- **Android Studio** (version récente, Ladybug ou plus)
- **JDK 17 à 21** — le JDK 25 est trop récent pour Gradle 8.9 (échec de build)
- Android SDK avec **API 36** (compileSdk) installé

## Ouvrir et lancer

1. **Ouvrir le dossier** `parent-guard` dans Android Studio (*Open*, pas *Import*).
2. Android Studio crée `local.properties` avec le chemin du SDK. Le **Gradle wrapper**
   (`gradlew`) est déjà inclus dans le dépôt.
3. Laisser la synchronisation Gradle télécharger les dépendances.
4. Brancher un téléphone (ou un émulateur) en **Android 8.0+** puis *Run ▶*.

### En ligne de commande

Le build debug est vérifié (`BUILD SUCCESSFUL`, APK généré dans
`app/build/outputs/apk/debug/`). Avec `JAVA_HOME` sur un JDK 17–21 :

```powershell
.\gradlew.bat assembleDebug
```

## Permissions à accorder (côté enfant)

À la main dans les réglages, ou à demander à l'exécution (non encore codé) :
localisation **en arrière-plan**, micro, contacts, notifications, **alarmes exactes**,
**affichage par-dessus les autres apps**, et activation du **Device Admin**.

---

## Ce qu'Android autorise — et ses limites

- **Écoute** : depuis Android 12, le **voyant micro** est toujours visible. L'app est conçue
  pour être transparente (notification + voyant). Enregistrer des tiers peut être **illégal** :
  à encadrer selon votre pays.
- **Anti-désinstallation** : efficace via **Device Admin**. Protection maximale uniquement en
  **Device Owner** (provisioning par QR code sur un téléphone remis à zéro).
- **Blocage des réglages** : Android ne permet pas de verrouiller totalement les Réglages
  système pour une app grand public ; on s'appuie sur Device Admin + écran de verrouillage.
- **Appels & SOS** : conçus pour rester accessibles même pendant une pause.

---

## Prochaines étapes suggérées

1. **Backend Firebase** (en place) : appairage par code, position en temps réel et SOS
   via Firestore. Config à faire dans [`FIREBASE_SETUP.md`](FIREBASE_SETUP.md).
   Reste : push FCM en arrière-plan (Cloud Function) pour les SOS app fermée.
2. **Carte** : intégrer Maps SDK (clé API) dans `ParentMapScreen`.
3. **Audio** : `AudioRecord` + WebRTC dans `ListenForegroundService`.
4. **Permissions runtime** : parcours de demande au premier lancement enfant.
5. **Code PIN parent** : protéger l'accès aux réglages et la désactivation de l'admin.
6. **Éditeur d'horaires** : remplacer `SampleRules` par des règles créées par le parent.

---

## Structure

```
app/src/main/java/com/parentguard/app/
├── MainActivity.kt            Routage selon le rôle
├── ParentGuardApp.kt          Application (canaux de notification)
├── data/AppPrefs.kt           Rôle, code PIN, réglages
├── admin/                     Device Admin (anti-désinstallation)
├── location/                  Service de localisation
├── listen/                    Service d'écoute transparente
├── sos/                       Déclencheur SOS
├── schedule/                  Pauses programmées (AlarmManager)
├── ui/onboarding/             Choix de rôle
├── ui/parent/                 Dashboard + Carte + Écoute + Blocage + Contacts
├── ui/child/                  SOS + écran de verrouillage
└── ui/theme/, ui/components/  Thème et composants partagés
```

La maquette interactive d'origine est dans [`mockup/parentguard.html`](mockup/parentguard.html).

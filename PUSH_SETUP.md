# Push SOS en arrière-plan (FCM + Cloud Function)

Objectif : le parent reçoit l'alerte SOS **même quand l'app ParentGuard est fermée**.

## Comment ça marche

1. Quand un parent ouvre l'app, celle-ci enregistre le **token FCM** de son téléphone
   dans Firestore : `families/{familyId}/parents/{uid}` → champ `fcmToken`
   (code : `FamilyRepository.registerParentToken`).
2. Quand l'enfant déclenche un SOS, l'app écrit un document dans
   `families/{familyId}/sos/{sosId}` (déjà en place).
3. La **Cloud Function** `onSosCreated` (dossier `functions/`) se déclenche sur cette
   écriture, lit les tokens parents de la famille et envoie un **push** à chacun.
4. L'app parent reçoit le push via `ParentGuardMessagingService` et affiche une
   notification SOS, app ouverte ou fermée.

## Déploiement (une seule fois)

### 1. Passer le projet Firebase au forfait Blaze
Les Cloud Functions exigent le forfait **Blaze** (paiement à l'usage).
Console Firebase → ⚙️ → **Utilisation et facturation** → **Modifier le forfait** → **Blaze**.
> Le volume de ParentGuard (quelques SOS) reste très largement dans le **palier gratuit**.
> Tu peux définir un **budget/alerte** (ex. 1 €) pour être tranquille.

### 2. Installer les outils (Node.js est déjà installé)
```powershell
npm install -g firebase-tools
firebase login
```

### 3. Installer les dépendances de la fonction
```powershell
cd functions
npm install
cd ..
```

### 4. Déployer
```powershell
firebase deploy --only functions --project parentguard-bebf4
```
(Remplace `parentguard-bebf4` par l'ID de ton projet Firebase si différent.)

Au premier déploiement, Firebase peut demander d'activer quelques API Google Cloud
(Cloud Functions, Cloud Build, Artifact Registry) : accepte.

## Tester

1. Ouvre l'app **parent** une fois (pour enregistrer son token), puis **ferme-la**.
2. Déclenche un **SOS** côté enfant.
3. Le parent doit recevoir une **notification push** même app fermée.

Logs utiles :
```powershell
firebase functions:log --project parentguard-bebf4
```

## Notes

- Les règles Firestore actuelles autorisent déjà la sous-collection `parents`
  (couverte par `families/{familyId}/{document=**}`). La Cloud Function utilise le
  SDK Admin et n'est pas soumise aux règles.
- Les tokens invalides (app désinstallée, etc.) sont nettoyés automatiquement par la fonction.
- iOS nécessiterait une configuration APNs supplémentaire ; ici le ciblage est Android.

# Configuration Firebase

Le fichier `app/google-services.json` fourni est un **placeholder** : il permet de
**compiler**, mais pas de se connecter à un vrai backend. Remplace-le par le tien.

## 1. Créer le projet

1. Va sur [console.firebase.google.com](https://console.firebase.google.com) → **Ajouter un projet**.
2. Nomme-le (ex. `parentguard`), crée-le (Analytics facultatif).

## 2. Ajouter l'app Android

1. Dans le projet → icône **Android**.
2. **Nom du package** : `com.parentguard.app` (doit correspondre exactement).
3. Télécharge le **`google-services.json`** généré et place-le dans `app/` (remplace le placeholder).

## 3. Activer les services

- **Authentication** → *Sign-in method* → active **Anonyme**.
- **Firestore Database** → *Créer une base* → mode **production**, puis colle ces règles
  (de test, à durcir avant toute mise en production) :

```
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    // Appairage : lisible par tout utilisateur authentifié (code à usage ciblé)
    match /pairingCodes/{code} {
      allow read, write: if request.auth != null;
    }
    // Données de famille : réservées aux utilisateurs authentifiés
    match /families/{familyId}/{document=**} {
      allow read, write: if request.auth != null;
    }
  }
}
```

> ⚠️ Ces règles autorisent tout compte authentifié à lire/écrire toute famille.
> Avant une vraie mise en service, restreins l'accès aux membres de la famille
> (vérifier l'appartenance via un champ `members`).

## 4. (Plus tard) Push SOS en arrière-plan

Pour notifier le parent même app fermée, il faudra **Cloud Messaging** + une
**Cloud Function** qui envoie le push quand un SOS est écrit dans Firestore.
Pour l'instant, l'alerte remonte tant que l'app parent est ouverte (écoute Firestore).

## 5. Rebuild

```powershell
.\gradlew.bat assembleDebug
```

Le plugin `google-services` régénère la config à partir de ton fichier.

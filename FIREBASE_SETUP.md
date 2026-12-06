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
- **Firestore Database** → *Créer une base* → mode **production**, puis colle les règles
  du fichier [`firestore.rules`](firestore.rules) dans l'onglet **Règles** → **Publier**.

Ces règles **durcies** réservent les données de chaque famille à ses **membres**
(le parent créateur, l'enfant rattaché, ou un parent avec token FCM). L'appartenance
est dérivée des données déjà écrites par l'app — aucune migration n'est nécessaire,
et les appareils déjà appairés restent membres.

> Historique : une première version « de test » autorisait tout compte authentifié à
> lire/écrire toute famille. Elle est remplacée par `firestore.rules`.

## 4. (Plus tard) Push SOS en arrière-plan

Pour notifier le parent même app fermée, il faudra **Cloud Messaging** + une
**Cloud Function** qui envoie le push quand un SOS est écrit dans Firestore.
Pour l'instant, l'alerte remonte tant que l'app parent est ouverte (écoute Firestore).

## 5. Rebuild

```powershell
.\gradlew.bat assembleDebug
```

Le plugin `google-services` régénère la config à partir de ton fichier.

# Dashboard parent (web)

Page unique à héberger sur ton serveur. Elle remplace le **mode parent** de l'app :
elle crée une « famille », affiche un **code d'appairage**, et montre la **position
en temps réel** de l'enfant (carte OpenStreetMap, pas de clé Google Maps) + les **SOS**.

## Héberger

C'est un fichier statique : copie **`index.html`** sur ton serveur web (Apache, Nginx,
n'importe quel hébergement statique). Rien à compiler.

> Sers-la en **HTTPS**. Firebase Auth et la géoloc n'aiment pas le HTTP non sécurisé.

## ⚠️ Étape indispensable : autoriser ton domaine

Sans ça, la connexion Firebase échouera (`auth/unauthorized-domain`) :

1. Console Firebase → **Authentication → Settings → Authorized domains**.
2. **Add domain** → saisis le domaine où tu héberges la page (ex. `dashboard.mon-serveur.fr`).
   (`localhost` est déjà autorisé pour tester en local.)

## Utilisation

1. Ouvre la page → elle affiche un **code à 6 caractères**.
2. Sur le **téléphone enfant**, dans l'app ParentGuard : choisis **Enfant**, saisis ce code,
   accorde la **localisation**.
3. La page passe de « en attente » à la **position en direct** (batterie, état en ligne, carte).
4. Le **bouton SOS** de l'enfant fait apparaître une bannière rouge sur la page.

« Générer un nouveau code » recrée une famille (si tu veux ré-appairer).

## Config

Le `firebaseConfig` dans `index.html` est pré-rempli depuis `google-services.json`.
Si la connexion échoue avec une erreur de **clé API**, crée une app **Web** dans Firebase
(Paramètres du projet → Tes applications → `</>`) et remplace l'objet `firebaseConfig`
par celui affiché.

## Limite

La page doit rester **ouverte** pour recevoir les mises à jour (comme le mode parent de
l'app aujourd'hui). Le push en arrière-plan viendra avec FCM.

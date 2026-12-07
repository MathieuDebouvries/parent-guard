# ParentGuard — Déclarations Google Play Console

> Aide-mémoire pour remplir « Contenu de l'app » et les formulaires de permissions
> lors de la soumission au **test fermé**. Textes prêts à recopier/adapter.
> Vérifie chaque libellé exact dans la console (Google change parfois le wording).
>
> **Rappel :** modèle de bonne foi, pas un avis juridique. Le traitement de données de
> localisation d'un mineur relève du RGPD — faire relire par un professionnel.

Référence rapide :
- **Public cible : adultes (18+)** — surtout PAS « conçu pour les enfants » (sinon programme Familles → permissions interdites).
- **App de surveillance assumée et transparente** : notification persistante, l'enfant est informé, ne jamais la présenter comme un outil d'espionnage.
- Politique de confidentialité : `https://mathieudebouvries.github.io/parent-guard/` (à activer par Mathieu).

---

## 1. Accès à l'application (App access)

L'app fonctionne par **appairage de deux téléphones** (parent + enfant) via un code ;
authentification **anonyme Firebase** (pas de login e-mail/mot de passe). Un évaluateur
Google avec un seul appareil ne verra pas le flux complet.

Dans **App access** → choisir *« Certaines fonctionnalités sont restreintes »* et fournir
ces instructions :

> L'application relie un téléphone « parent » et un téléphone « enfant » via un code
> d'appairage. Il n'y a pas de compte à identifiant/mot de passe (connexion anonyme).
> Pour tester sur un seul appareil : au premier lancement, choisir « Je suis le parent »
> pour accéder au tableau de bord parent (carte, blocage, contacts, SOS), puis relancer
> et choisir « Téléphone de l'enfant » pour voir le parcours de permissions et le bouton
> SOS. L'appairage complet nécessite deux appareils ; une démonstration vidéo peut être
> fournie sur demande.

---

## 2. Classification du contenu (Content rating)

Questionnaire IARC — réponses honnêtes pour une app utilitaire :
- Catégorie : **Utilitaire / Outils / Référence** (pas jeu).
- Violence, sexualité, langage grossier, drogues, jeux d'argent : **Non** à tout.
- Partage de localisation de l'utilisateur : **Oui** (déclaré) → sans incidence sur la classe.
- Résultat attendu : **Tous publics / PEGI 3**.

---

## 3. Public cible et contenu (Target audience & content)

**Le point le plus sensible.**

- Tranches d'âge cible : **18 ans et plus uniquement**. Ne cocher **aucune** tranche
  en dessous de 18 ans. (L'app est installée et pilotée par le parent ; l'enfant n'est
  pas le « public » au sens de Google.)
- « Souhaitez-vous participer au programme **Conçu pour les familles** ? » → **Non**.
- « Votre app attire-t-elle les enfants (visuels, personnages…) ? » → **Non**.

> Justification si demandée : ParentGuard est un outil de contrôle parental destiné aux
> **parents** (adultes), qui l'installent et le configurent. Il n'est ni conçu pour, ni
> commercialisé auprès des enfants.

---

## 4. Sécurité des données (Data safety)

Déclarer **exactement** ce que l'app traite (cohérent avec la politique de confidentialité).

Réglages généraux :
- Collecte/partage de données : **Oui**.
- Données chiffrées en transit (HTTPS/TLS) : **Oui**.
- L'utilisateur peut demander la **suppression** des données : **Oui** (par e-mail de contact).

Pour chaque type : *collecté ? partagé ? éphémère ou stocké ? obligatoire ? finalités ?*
« Partagé » = transmis vers Firebase (sous-traitant) et visible par le parent appairé.

| Type de donnée (catégorie Google) | Collecté | Partagé | Finalités |
|---|---|---|---|
| **Position précise** (Localisation) | Oui | Oui | Fonctionnalité de l'app ; contrôle parental |
| **Contacts** (noms + numéros du téléphone enfant) | Oui | Oui | Fonctionnalité de l'app |
| **Informations sur l'app et les performances** → *Autres* : batterie, événements de zone, alertes SOS, horaires | Oui | Oui | Fonctionnalité de l'app |
| **Identifiants** → *ID de l'appareil ou autres ID* : identifiant anonyme, jeton FCM | Oui | Oui | Fonctionnalité de l'app ; notifications |

- Toutes : **obligatoires** (cœur du service), **non éphémères** (stockées dans Firestore).
- **Aucune** donnée utilisée à des fins **publicitaires** ou de **suivi marketing**.
- Pas de données financières, de santé, de messages, d'historique de navigation.

---

## 5. Permissions sensibles — déclarations

### 5a. Localisation en arrière-plan (`ACCESS_BACKGROUND_LOCATION`)
Formulaire de **déclaration de permission** + **vidéo de démonstration** exigés.
- Cas d'usage principal à cocher : **Partage de localisation familiale**.
- Texte de justification :

> ParentGuard est une application de contrôle parental transparente. La localisation en
> arrière-plan permet au parent de voir la position en temps réel de son enfant et de
> recevoir des alertes d'entrée/sortie de zones sûres, même lorsque l'application n'est
> pas au premier plan. L'enfant est informé de la présence de l'application ; la
> fonctionnalité est configurée par le parent et est essentielle au service.

- Vidéo à prévoir : montrer l'écran enfant où la permission « Toujours autoriser » est
  demandée et expliquée, puis la carte côté parent affichant la position.

### 5b. Alarmes exactes (`SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM`)
- Déclaration « Alarmes et rappels » si demandée.

> Utilisées pour déclencher les pauses d'écran programmées (blocage) à l'heure exacte
> définie par le parent.

### 5c. Services de premier plan — Localisation (`FOREGROUND_SERVICE_LOCATION`)
Android 14+ → déclaration « Foreground service » dans « Contenu de l'app ».
- Type : **Localisation**.

> Service de premier plan utilisé pour partager en continu la position de l'enfant avec
> le parent, avec une notification persistante visible.

### 5d. Affichage par-dessus les autres apps (`SYSTEM_ALERT_WINDOW`)
> Affiche l'écran de pause par-dessus les autres applications pendant les plages de
> blocage programmées par le parent.

### 5e. Administrateur de l'appareil (Device Admin, anti-désinstallation)
⚠️ **Zone surveillée par Google.** Pas de formulaire standard, mais revue possible.
> L'API Device Admin empêche l'enfant de désinstaller ParentGuard ou de contourner les
> pauses. Usage transparent de contrôle parental, activé par le parent à l'installation.

### 5f. Appel téléphonique (`CALL_PHONE`)
> Permet de lancer un appel vers un parent depuis le bouton SOS / les contacts approuvés.

---

## 6. App de surveillance (politique Google Play)

Les apps de surveillance sont autorisées **uniquement** pour surveiller ses enfants (ou
employés avec consentement), et doivent :
- **ne pas se cacher** : icône visible, pas de mode furtif ✔ (ParentGuard est visible) ;
- afficher une **notification persistante** pendant la surveillance ✔ (service de premier
  plan avec notif) ;
- **ne jamais** être présentées comme un outil d'espionnage. Dans la fiche Store, employer
  « contrôle parental », « transparent », « bienveillant » — éviter « espionner »,
  « secret », « caché », « surveiller à son insu ».

---

## 7. Divers fiche & conformité

- **Politique de confidentialité (URL)** : à renseigner dans la fiche **et** dans
  « Contenu de l'app ». → `https://mathieudebouvries.github.io/parent-guard/`
- **Catégorie d'app** : *Parentalité* (ou *Outils*).
- **Publicités** : l'app **ne contient pas** de publicités → le déclarer.
- **Compte & suppression de données** : fournir le moyen de suppression (e-mail
  `parent.guard3675@gmail.com`), déjà décrit dans la politique (§8).

---

## 8. À NE PAS oublier avant la PRODUCTION (hors test fermé)

- `targetSdk` **34 → 35** (exigence Play production ; vérifier l'affichage edge-to-edge Android 15).
- 12 testeurs opt-in **14 jours continus** sur la piste **fermée** avant de demander l'accès production.

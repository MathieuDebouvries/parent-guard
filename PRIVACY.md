# Politique de confidentialité — ParentGuard

**Dernière mise à jour : [JJ/MM/AAAA]**

> ⚠️ **Modèle à relire.** Ce document est un point de départ sérieux mais générique.
> Avant publication, remplace les champs entre crochets `[…]` et fais-le relire par un
> professionnel (le traitement de données de localisation d'un **mineur** relève du RGPD).

ParentGuard est une application de contrôle parental **bienveillante et transparente** :
l'enfant sait que l'application est installée sur son téléphone. La présente politique
explique quelles données sont traitées, pourquoi, et quels sont tes droits.

---

## 1. Éditeur / responsable du traitement

- **Éditeur :** [Nom de l'éditeur ou du développeur]
- **Contact :** [adresse e-mail de contact]
- **Pays :** [pays]

---

## 2. À qui s'adresse l'application

ParentGuard s'installe sur **deux téléphones** reliés par un code d'appairage :
- le téléphone du **parent** (qui consulte les informations),
- le téléphone de l'**enfant** (dont certaines informations sont partagées avec le parent).

L'installation et la configuration sont réalisées par le **titulaire de l'autorité
parentale**, qui consent au traitement décrit ci-dessous pour son enfant mineur.

---

## 3. Données traitées

Selon les autorisations accordées sur le téléphone de l'enfant, l'application peut traiter :

| Donnée | Origine | Finalité |
|---|---|---|
| **Position GPS** de l'enfant | Téléphone enfant | Permettre au parent de localiser l'enfant et de recevoir des alertes de zone |
| **Niveau de batterie** | Téléphone enfant | Informer le parent de l'autonomie restante |
| **Répertoire (noms + numéros)** | Téléphone enfant | Permettre au parent de consulter les contacts de l'enfant |
| **Événements d'entrée/sortie de zone** | Téléphone enfant | Alerter le parent quand l'enfant entre/sort d'une zone définie |
| **Alertes SOS** (horodatage + position) | Téléphone enfant | Prévenir le parent en cas d'urgence |
| **Zones sûres** (nom, centre, rayon) | Téléphone parent | Définir les zones à surveiller |
| **Horaires de blocage** | Téléphone parent | Programmer les pauses d'utilisation du téléphone |
| **Identifiant d'appareil anonyme** | Généré par Firebase | Relier parent et enfant sans compte nominatif |
| **Jeton de notification (FCM)** | Google Firebase | Envoyer les notifications push (ex. alerte SOS) |

L'application **ne collecte pas** : nom de compte Google, adresse e-mail, mot de passe,
historique de navigation, contenu des messages.

> **Fonction d'écoute audio :** si une future version propose l'écoute de l'environnement
> de l'enfant, elle sera **transparente** (notification visible + voyant micro). Cette
> version-ci **n'enregistre aucun son**. Retire ce paragraphe ou adapte-le selon la version publiée.

---

## 4. Finalités et base légale

Les données sont traitées uniquement pour fournir les fonctionnalités de contrôle
parental ci-dessus. La base légale est le **consentement** du titulaire de l'autorité
parentale (et, selon l'âge et le pays, de l'enfant), recueilli à l'installation.

Nous **ne vendons pas** tes données et ne les utilisons **pas à des fins publicitaires**.

---

## 5. Données concernant un mineur

ParentGuard traite des données d'un enfant mineur à la seule initiative et sous la
responsabilité de son parent/tuteur. L'enfant est **informé** de la présence de
l'application (principe de transparence). Le parent peut à tout moment supprimer les
données (voir §8).

---

## 6. Partage des données

- Les données sont **partagées entre les membres d'une même famille** (parent ↔ enfant appairés).
- Elles sont hébergées et traitées par **Google Firebase** (Authentication, Cloud
  Firestore, Cloud Messaging, Cloud Functions) en tant que **sous-traitant technique**.
  Voir la politique de confidentialité de Google : https://policies.google.com/privacy
- L'affichage de la carte utilise **Google Maps SDK**.
- Aucune donnée n'est vendue ni transmise à des tiers à des fins commerciales.

Les règles d'accès à la base de données restreignent la lecture/écriture aux **membres de
la famille concernée**.

---

## 7. Transferts hors UE

Les services Google peuvent traiter des données en dehors de l'Union européenne, dans le
cadre des garanties prévues par Google (clauses contractuelles types). Voir le lien ci-dessus.

---

## 8. Conservation et suppression

- Les données sont conservées tant que l'application reste appairée et utilisée.
- Le parent peut **supprimer** les zones, les règles et dissocier les appareils.
- Pour une **suppression complète** des données de la famille, contacte-nous à
  [adresse e-mail de contact] ; la demande est traitée sous [délai, ex. 30 jours].

---

## 9. Sécurité

- Authentification des appareils via Firebase.
- Accès aux données restreint aux membres de la famille par des règles serveur.
- Les communications avec Firebase sont chiffrées (HTTPS/TLS).

Aucun système n'étant infaillible, nous ne pouvons garantir une sécurité absolue.

---

## 10. Tes droits (RGPD)

Tu disposes des droits d'**accès, de rectification, d'effacement, de limitation,
d'opposition et de portabilité** sur les données traitées. Pour les exercer, écris à
[adresse e-mail de contact]. Tu peux aussi introduire une réclamation auprès de l'autorité
de contrôle compétente (en France, la **CNIL** — www.cnil.fr).

---

## 11. Autorisations Android utilisées

Localisation (y compris en arrière-plan), Contacts, Notifications, Alarmes exactes,
Affichage par-dessus les autres apps, Micro (si l'écoute est activée dans une future
version), et Administrateur de l'appareil (anti-désinstallation). Chaque autorisation sert
uniquement la fonctionnalité correspondante décrite au §3.

---

## 12. Modifications

Cette politique peut être mise à jour. La date en haut de page indique la dernière version.
En cas de changement important, nous t'en informerons dans l'application.

---

## 13. Contact

Pour toute question relative à cette politique ou à tes données :
**[adresse e-mail de contact]**

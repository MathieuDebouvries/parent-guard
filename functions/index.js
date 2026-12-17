const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");

initializeApp();

/** Quota mensuel d'écoute ambiante pour la formule Premium : 20 minutes. */
const MIC_QUOTA_SEC = 20 * 60;

/**
 * À chaque SOS écrit dans `families/{familyId}/sos/{sosId}`, envoie une
 * notification push à tous les appareils parents enregistrés de la famille,
 * pour qu'ils soient alertés même si l'app ParentGuard est fermée.
 *
 * Les tokens parents sont stockés par l'app sous
 * `families/{familyId}/parents/{uid}` avec un champ `fcmToken`.
 */
exports.onSosCreated = onDocumentCreated(
  "families/{familyId}/sos/{sosId}",
  async (event) => {
    const snap = event.data;
    if (!snap) return;

    const sos = snap.data() || {};
    const familyId = event.params.familyId;

    const childName = sos.name || "Votre enfant";
    const hasLoc = typeof sos.lat === "number" && typeof sos.lng === "number";
    const body = hasLoc
      ? `${childName} a déclenché un SOS. Position partagée.`
      : `${childName} a déclenché un SOS.`;

    const db = getFirestore();
    const parents = await db
      .collection("families").doc(familyId)
      .collection("parents").get();

    const tokens = parents.docs
      .map((d) => d.get("fcmToken"))
      .filter((t) => typeof t === "string" && t.length > 0);

    if (tokens.length === 0) {
      console.log(`SOS ${familyId} : aucun token parent enregistré, rien à envoyer.`);
      return;
    }

    const message = {
      tokens,
      notification: {
        title: `🚨 Alerte SOS de ${childName}`,
        body,
      },
      data: {
        childName: String(childName),
        body,
        lat: hasLoc ? String(sos.lat) : "",
        lng: hasLoc ? String(sos.lng) : "",
      },
      android: {
        priority: "high",
        notification: { channelId: "sos" },
      },
    };

    const res = await getMessaging().sendEachForMulticast(message);
    console.log(`SOS ${familyId} : ${res.successCount}/${tokens.length} push envoyés.`);

    // Supprime les tokens devenus invalides pour garder la liste propre.
    const cleanups = [];
    res.responses.forEach((r, i) => {
      if (r.success) return;
      const code = r.error && r.error.code;
      if (
        code === "messaging/invalid-registration-token" ||
        code === "messaging/registration-token-not-registered"
      ) {
        cleanups.push(parents.docs[i].ref.delete());
      }
    });
    await Promise.all(cleanups);
  }
);

/**
 * Écoute ambiante : à chaque demande écrite par le parent dans
 * `families/{familyId}/micRequests/{requestId}`, envoie un push FCM **haute
 * priorité** et **silencieux** (data-only) au téléphone de l'enfant, pour que
 * celui-ci enregistre un court extrait sonore (service `MicRecordingService`).
 *
 * La haute priorité est indispensable : sans elle, Android (14+) bloque le
 * démarrage d'un service micro en avant-plan quand l'app enfant est en tâche de fond.
 *
 * Le token FCM de l'enfant est stocké par l'app sur son document
 * `families/{familyId}/children/{childId}` (champ `fcmToken`).
 *
 * NB : le contrôle « abonnement actif + quota mensuel » sera ajouté ici à l'étape 5.
 */
exports.onMicRequestCreated = onDocumentCreated(
  "families/{familyId}/micRequests/{requestId}",
  async (event) => {
    const snap = event.data;
    if (!snap) return;

    const req = snap.data() || {};
    const familyId = event.params.familyId;
    const requestId = event.params.requestId;

    // On ne traite que les demandes nouvelles (en attente).
    if (req.status && req.status !== "pending") return;

    const durationSec = Number.isFinite(req.durationSec) ? req.durationSec : 30;

    const db = getFirestore();

    // Verrou abonnement (vérif « simple ») : l'écoute ambiante est réservée au Premium.
    // La formule est publiée par l'app sur le document de la famille (champ `tier`).
    const familyDoc = await db.collection("families").doc(familyId).get();
    const tier = familyDoc.get("tier") || "FREE";
    if (tier !== "PREMIUM") {
      console.log(`micRequest ${familyId}/${requestId} : refusé, formule ${tier} (Premium requis).`);
      await snap.ref.set(
        { status: "failed", error: "not_premium", failedAt: FieldValue.serverTimestamp() },
        { merge: true }
      );
      return;
    }

    // Quota mensuel (20 min/mois) : remis à zéro à chaque mois civil (approximation
    // simple du « reset au renouvellement »). Le compteur vit dans micUsage/{YYYY-MM}.
    const monthKey = new Date().toISOString().slice(0, 7); // "YYYY-MM"
    const usageRef = db
      .collection("families").doc(familyId)
      .collection("micUsage").doc(monthKey);
    const usageSnap = await usageRef.get();
    const usedSec = usageSnap.get("usedSec") || 0;
    if (usedSec + durationSec > MIC_QUOTA_SEC) {
      console.log(
        `micRequest ${familyId}/${requestId} : quota mensuel atteint (${usedSec}/${MIC_QUOTA_SEC}s).`
      );
      await snap.ref.set(
        { status: "failed", error: "quota_exceeded", failedAt: FieldValue.serverTimestamp() },
        { merge: true }
      );
      return;
    }

    // Retrouve l'enfant ciblé : childId indiqué dans la demande, sinon le premier enfant.
    let childDoc = null;
    if (req.childId) {
      const d = await db
        .collection("families").doc(familyId)
        .collection("children").doc(req.childId).get();
      if (d.exists) childDoc = d;
    }
    if (!childDoc) {
      const children = await db
        .collection("families").doc(familyId)
        .collection("children").limit(1).get();
      childDoc = children.docs[0] || null;
    }

    const token = childDoc && childDoc.get("fcmToken");
    if (!token) {
      console.log(`micRequest ${familyId}/${requestId} : aucun token enfant.`);
      await snap.ref.set(
        { status: "failed", error: "no_child_token", failedAt: FieldValue.serverTimestamp() },
        { merge: true }
      );
      return;
    }

    const message = {
      token,
      data: {
        type: "mic_request",
        requestId: String(requestId),
        durationSec: String(durationSec),
      },
      android: {
        priority: "high",
      },
    };

    try {
      await getMessaging().send(message);
      console.log(`micRequest ${familyId}/${requestId} : push envoyé à l'enfant.`);
      await snap.ref.set(
        { status: "sent", sentAt: FieldValue.serverTimestamp() },
        { merge: true }
      );
      // Décompte la durée demandée du quota mensuel.
      await usageRef.set(
        { usedSec: FieldValue.increment(durationSec), updatedAt: FieldValue.serverTimestamp() },
        { merge: true }
      );
    } catch (e) {
      const code = e && e.code;
      console.error(`micRequest ${familyId}/${requestId} : échec push`, code || e);

      // Token enfant devenu invalide : on le nettoie pour éviter d'autres échecs.
      if (
        code === "messaging/invalid-registration-token" ||
        code === "messaging/registration-token-not-registered"
      ) {
        await childDoc.ref.set({ fcmToken: FieldValue.delete() }, { merge: true });
      }

      await snap.ref.set(
        { status: "failed", error: "push_failed", failedAt: FieldValue.serverTimestamp() },
        { merge: true }
      );
    }
  }
);

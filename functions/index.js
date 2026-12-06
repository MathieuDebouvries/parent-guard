const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");

initializeApp();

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

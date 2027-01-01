import { readFileSync } from "node:fs";
import { initializeTestEnvironment } from "@firebase/rules-unit-testing";
import { Bytes, doc, serverTimestamp, setDoc } from "firebase/firestore";

export const createEnv = () =>
  initializeTestEnvironment({
    projectId: "demo-mini-love",
    firestore: { rules: readFileSync("firestore.rules", "utf8"), host: "127.0.0.1", port: 8080 },
    storage: { rules: readFileSync("storage.rules", "utf8"), host: "127.0.0.1", port: 9199 },
  });

export const bytes = (size = 20) => Bytes.fromUint8Array(new Uint8Array(size));

/** Two couples: c1 is alex and sam, c2 is mallory and a partner. "old" has ended. */
export const seed = (env) =>
  env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, "couples/c1"), { memberIds: ["alex", "sam"], status: "ACTIVE" });
    await setDoc(doc(db, "couples/c2"), { memberIds: ["mallory", "pat"], status: "ACTIVE" });
    await setDoc(doc(db, "couples/old"), { memberIds: ["alex", "sam"], status: "ENDED" });
    await setDoc(doc(db, "users/alex"), { coupleId: "c1" });
    await setDoc(doc(db, "invites/open"), { inviterId: "alex", status: "OPEN" });
    await setDoc(doc(db, "invites/claimed"), { inviterId: "alex", claimerId: "sam", status: "CLAIMED" });
    await setDoc(doc(db, "couples/c1/messages/m1"), message("alex"));
    await setDoc(doc(db, "couples/old/messages/m1"), message("alex"));
    await setDoc(doc(db, "couples/c1/memories/x1"), memory("alex"));
    await setDoc(doc(db, "couples/c1/nudges/alex"), { lastSentAt: serverTimestamp() });
  });

export const message = (senderId, extra = {}) => ({
  senderId,
  payload: bytes(),
  mediaId: null,
  createdAt: serverTimestamp(),
  deliveredAt: null,
  seenAt: null,
  deletedAt: null,
  updatedAt: serverTimestamp(),
  ...extra,
});

export const memory = (addedBy, extra = {}) => ({
  addedBy,
  mediaId: "media1",
  payload: bytes(),
  createdAt: serverTimestamp(),
  ...extra,
});

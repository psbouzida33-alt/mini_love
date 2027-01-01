import { readFileSync } from "node:fs";
import { initializeTestEnvironment } from "@firebase/rules-unit-testing";
import { Bytes, Timestamp, doc, serverTimestamp, setDoc } from "firebase/firestore";

export const createEnv = () =>
  initializeTestEnvironment({
    projectId: "demo-mini-love",
    firestore: { rules: readFileSync("firestore.rules", "utf8"), host: "127.0.0.1", port: 8080 },
  });

export const bytes = (size = 20) => Bytes.fromUint8Array(new Uint8Array(size));
export const inMinutes = (n) => Timestamp.fromMillis(Date.now() + n * 60_000);
export const C1 = "c1-aaaaaaaaaaaaaaaaaaaaaa";
export const ENDED = "ended-aaaaaaaaaaaaaaaaaa";
export const WAITING = "waiting-aaaaaaaaaaaaaaaa";
export const CLAIMED = "claimed-aaaaaaaaaaaaaaaa";
export const EXPIRED = "expired-aaaaaaaaaaaaaaaa";

export const invite = (inviterId, extra = {}) => ({
  inviterId, claimerId: null, memberIds: [inviterId], status: "WAITING",
  claim: null, grant: null, createdAt: serverTimestamp(), expiresAt: inMinutes(30), ...extra,
});
export const message = (senderId, extra = {}) => ({
  senderId, payload: bytes(), createdAt: serverTimestamp(), deliveredAt: null, seenAt: null,
  deletedAt: null, updatedAt: serverTimestamp(), ...extra,
});
export const memory = (addedBy, extra = {}) => ({ addedBy, payload: bytes(), createdAt: serverTimestamp(), ...extra });

/** alex and sam are a couple. mallory is a stranger. */
export const seed = (env) =>
  env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const pair = { claimerId: "sam", memberIds: ["alex", "sam"] };
    await setDoc(doc(db, "couples", C1), invite("alex", { ...pair, status: "ACTIVE" }));
    await setDoc(doc(db, "couples", ENDED), invite("alex", { ...pair, status: "ENDED" }));
    await setDoc(doc(db, "couples", WAITING), invite("alex"));
    await setDoc(doc(db, "couples", CLAIMED), invite("alex", { status: "CLAIMED", claimerId: "sam", claim: bytes() }));
    await setDoc(doc(db, "couples", EXPIRED), invite("alex", { expiresAt: inMinutes(-1) }));
    await setDoc(doc(db, "users/alex"), { coupleId: C1 });
    for (const c of [C1, ENDED]) await setDoc(doc(db, "couples", c, "messages/m1"), message("alex"));
    await setDoc(doc(db, "couples", C1, "memories/x1"), memory("alex"));
    await setDoc(doc(db, "couples", C1, "profiles/alex"), { payload: bytes(), updatedAt: serverTimestamp() });
    await setDoc(doc(db, "couples", C1, "nudges/alex"), { lastSentAt: inMinutes(-6) });
    await setDoc(doc(db, "couples", C1, "nudges/sam"), { lastSentAt: inMinutes(-4) });
  });

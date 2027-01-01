import { assertFails, assertSucceeds } from "@firebase/rules-unit-testing";
import {
  Timestamp, collection, deleteDoc, doc, getDoc, getDocs, serverTimestamp, setDoc, updateDoc,
} from "firebase/firestore";
import { afterAll, beforeAll, beforeEach, describe, expect, it } from "vitest";
import { bytes, createEnv, memory, message, seed } from "./env.js";

let env, alex, sam, mallory, nobody;
const now = serverTimestamp;
const past = Timestamp.fromMillis(Date.now() - 3_600_000);
const M1 = "couples/c1/messages/m1";

beforeAll(async () => {
  env = await createEnv();
  alex = env.authenticatedContext("alex").firestore();
  sam = env.authenticatedContext("sam").firestore();
  mallory = env.authenticatedContext("mallory").firestore();
  nobody = env.unauthenticatedContext().firestore();
});
beforeEach(async () => {
  await env.clearFirestore();
  await seed(env);
});
afterAll(() => env.cleanup());

describe("a stranger", () => {
  const paths = [
    "couples/c1", M1, "couples/c1/memories/x1", "couples/c1/profiles/alex", "couples/c1/shared/settings",
    "couples/c1/nudges/alex", "users/alex", "users/alex/devices/current", "invites/open", "invites/claimed",
  ];
  it.each(paths)("cannot read or write %s", async (path) => {
    for (const db of [mallory, nobody]) {
      await assertFails(getDoc(doc(db, path)));
      await assertFails(setDoc(doc(db, path), { payload: bytes(), updatedAt: now() }));
      await assertFails(deleteDoc(doc(db, path)));
    }
  });
  it("cannot list or add messages", async () => {
    await assertFails(getDocs(collection(mallory, "couples/c1/messages")));
    await assertFails(setDoc(doc(mallory, "couples/c1/messages/x"), message("mallory")));
    await assertFails(setDoc(doc(mallory, "couples/c1/messages/x"), message("alex")));
  });
});

describe("pairing data", () => {
  it("is never written by the app", async () => {
    await assertFails(setDoc(doc(alex, "couples/new"), { memberIds: ["alex", "pat"], status: "ACTIVE" }));
    await assertFails(updateDoc(doc(alex, "couples/c1"), { memberIds: ["alex", "sam", "pat"] }));
    await assertFails(updateDoc(doc(alex, "couples/old"), { status: "ACTIVE" }));
    await assertFails(setDoc(doc(alex, "users/alex"), { coupleId: "c2" }));
    await assertFails(updateDoc(doc(sam, "invites/claimed"), { status: "COMPLETED" }));
    await assertFails(setDoc(doc(alex, "invites/mine"), { inviterId: "alex" }));
  });
  it("lets each side read its own invite", async () => {
    await assertSucceeds(getDoc(doc(alex, "invites/open")));
    await assertSucceeds(getDoc(doc(sam, "invites/claimed")));
    await assertFails(getDoc(doc(sam, "invites/open")));
  });
  it("closes the content once the pairing ends", async () => {
    await assertSucceeds(getDoc(doc(sam, "couples/old")));
    await assertFails(getDoc(doc(sam, "couples/old/messages/m1")));
    await assertFails(setDoc(doc(sam, "couples/old/messages/m2"), message("sam")));
  });
});

describe("sending", () => {
  const send = (data) => setDoc(doc(alex, "couples/c1/messages/new"), data);
  it("works for a partner", async () => {
    await assertSucceeds(send(message("alex")));
    await assertSucceeds(getDocs(collection(sam, "couples/c1/messages")));
  });
  it("lets the app check for an existing message first", () =>
    assertSucceeds(getDoc(doc(alex, "couples/c1/messages/not-there"))));
  it.each([
    ["as the partner", () => message("sam")],
    ["already seen", () => message("alex", { deliveredAt: now(), seenAt: now() })],
    ["with a false time", () => message("alex", { createdAt: past })],
    ["with extra fields", () => message("alex", { note: "hi" })],
    ["with readable text", () => message("alex", { payload: "hi" })],
    ["with an oversized payload", () => message("alex", { payload: bytes(65537) })],
  ])("is refused %s", (_, build) => assertFails(send(build())));
  it("is refused twice with the same ID", () => assertFails(setDoc(doc(alex, M1), message("alex"))));
});

describe("receipts", () => {
  const update = (db, data) => updateDoc(doc(db, M1), { updatedAt: now(), ...data });
  it("go from delivered to seen", async () => {
    await assertSucceeds(update(sam, { deliveredAt: now() }));
    await assertSucceeds(update(sam, { seenAt: now() }));
    const saved = (await getDoc(doc(alex, M1))).data();
    expect(saved.seenAt.toMillis()).toBeGreaterThanOrEqual(saved.deliveredAt.toMillis());
  });
  it("can set both at once", () => assertSucceeds(update(sam, { deliveredAt: now(), seenAt: now() })));
  it("cannot be set by the sender", () => assertFails(update(alex, { deliveredAt: now(), seenAt: now() })));
  it("cannot be backdated", () => assertFails(update(sam, { deliveredAt: past })));
  it("cannot skip delivered", () => assertFails(update(sam, { seenAt: now() })));
  it("cannot be changed or removed", async () => {
    await assertSucceeds(update(sam, { deliveredAt: now(), seenAt: now() }));
    await new Promise((resolve) => setTimeout(resolve, 20));
    await assertFails(update(sam, { seenAt: now() }));
    await assertFails(update(sam, { seenAt: null }));
  });
  it("cannot change the message itself", () =>
    assertFails(update(sam, { deliveredAt: now(), payload: bytes(5) })));
});

describe("deleting for both", () => {
  const erase = (db, extra = {}) =>
    updateDoc(doc(db, M1), { payload: null, deletedAt: now(), updatedAt: now(), ...extra });
  it("works for the sender", () => assertSucceeds(erase(alex)));
  it("is refused for the receiver", () => assertFails(erase(sam)));
  it("cannot be used to edit", () => assertFails(erase(alex, { payload: bytes(5) })));
  it("cannot remove the record", () => assertFails(deleteDoc(doc(alex, M1))));
  it("still accepts a receipt afterwards", async () => {
    await assertSucceeds(erase(alex));
    await assertSucceeds(updateDoc(doc(sam, M1), { deliveredAt: now(), updatedAt: now() }));
  });
});

describe("shared content", () => {
  it("lets both partners add and remove memories", async () => {
    await assertSucceeds(setDoc(doc(sam, "couples/c1/memories/x2"), memory("sam")));
    await assertSucceeds(getDocs(collection(alex, "couples/c1/memories")));
    await assertSucceeds(deleteDoc(doc(sam, "couples/c1/memories/x1")));
    await assertFails(setDoc(doc(sam, "couples/c1/memories/x3"), memory("alex")));
    await assertFails(updateDoc(doc(sam, "couples/c1/memories/x2"), { payload: bytes(5) }));
  });
  it("lets each person change only their own profile", async () => {
    const profile = { payload: bytes(), updatedAt: now() };
    await assertSucceeds(setDoc(doc(sam, "couples/c1/profiles/sam"), profile));
    await assertSucceeds(getDoc(doc(alex, "couples/c1/profiles/sam")));
    await assertFails(setDoc(doc(alex, "couples/c1/profiles/sam"), profile));
  });
  it("lets both change the shared settings", async () => {
    for (const db of [alex, sam]) {
      await assertSucceeds(setDoc(doc(db, "couples/c1/shared/settings"), { payload: bytes(), updatedAt: now() }));
    }
  });
  it("keeps the nudge cooldown on the server", async () => {
    await assertSucceeds(getDoc(doc(alex, "couples/c1/nudges/alex")));
    await assertFails(setDoc(doc(alex, "couples/c1/nudges/alex"), { lastSentAt: past }));
  });
  it("keeps the push token private, even from the partner", async () => {
    await assertSucceeds(setDoc(doc(alex, "users/alex/devices/current"), { deviceId: "d", fcmToken: "t" }));
    await assertFails(getDoc(doc(sam, "users/alex/devices/current")));
  });
});

import { assertFails, assertSucceeds } from "@firebase/rules-unit-testing";
import { collection, deleteDoc, doc, getDoc, getDocs, serverTimestamp, setDoc, updateDoc } from "firebase/firestore";
import { afterAll, beforeAll, beforeEach, describe, expect, it } from "vitest";
import { C1, ENDED, bytes, createEnv, inMinutes, memory, message, seed } from "./env.js";

let env, alex, sam, mallory, nobody;
const now = serverTimestamp;
const past = inMinutes(-60);
const M1 = `couples/${C1}/messages/m1`;

beforeAll(async () => {
  env = await createEnv();
  [alex, sam, mallory] = ["alex", "sam", "mallory"].map((u) => env.authenticatedContext(u).firestore());
  nobody = env.unauthenticatedContext().firestore();
});
beforeEach(async () => {
  await env.clearFirestore();
  await seed(env);
});
afterAll(() => env.cleanup());

describe("a stranger", () => {
  const paths = ["", "/messages/m1", "/memories/x1", "/profiles/alex", "/shared/settings", "/nudges/alex"];
  it.each(paths)("cannot read or write the couple's %s", async (path) => {
    for (const db of [mallory, nobody]) {
      await assertFails(getDoc(doc(db, `couples/${C1}${path}`)));
      await assertFails(setDoc(doc(db, `couples/${C1}${path}`), { payload: bytes(), updatedAt: now() }));
      await assertFails(deleteDoc(doc(db, `couples/${C1}${path}`)));
    }
  });
  it("cannot list or add messages", async () => {
    await assertFails(getDocs(collection(mallory, `couples/${C1}/messages`)));
    await assertFails(setDoc(doc(mallory, `couples/${C1}/messages/x`), message("mallory")));
    await assertFails(setDoc(doc(mallory, `couples/${C1}/messages/x`), message("alex")));
  });
});

it("closes the content once the pairing ends", async () => {
  await assertSucceeds(getDoc(doc(sam, `couples/${ENDED}`)));
  await assertFails(getDoc(doc(sam, `couples/${ENDED}/messages/m1`)));
  await assertFails(setDoc(doc(sam, `couples/${ENDED}/messages/m2`), message("sam")));
});

describe("sending", () => {
  const send = (data) => setDoc(doc(alex, `couples/${C1}/messages/new`), data);
  it("works for a partner, also with a small photo", async () => {
    await assertSucceeds(send(message("alex", { payload: bytes(900000) })));
    await assertSucceeds(getDocs(collection(sam, `couples/${C1}/messages`)));
  });
  it("lets the app check for an existing message first", () =>
    assertSucceeds(getDoc(doc(alex, `couples/${C1}/messages/not-there`))));
  it.each([
    ["as the partner", () => message("sam")],
    ["already seen", () => message("alex", { deliveredAt: now(), seenAt: now() })],
    ["with a false time", () => message("alex", { createdAt: past })],
    ["with extra fields", () => message("alex", { note: "hi" })],
    ["with readable text", () => message("alex", { payload: "hi" })],
    ["with an oversized payload", () => message("alex", { payload: bytes(921601) })],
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
  it("cannot change the message itself", () => assertFails(update(sam, { deliveredAt: now(), payload: bytes(5) })));
});

describe("deleting for both", () => {
  const erase = (db, extra = {}) => updateDoc(doc(db, M1), { payload: null, deletedAt: now(), updatedAt: now(), ...extra });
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
    await assertSucceeds(setDoc(doc(sam, `couples/${C1}/memories/x2`), memory("sam")));
    await assertSucceeds(getDocs(collection(alex, `couples/${C1}/memories`)));
    await assertSucceeds(deleteDoc(doc(sam, `couples/${C1}/memories/x1`)));
    await assertFails(setDoc(doc(sam, `couples/${C1}/memories/x3`), memory("alex")));
    await assertFails(updateDoc(doc(sam, `couples/${C1}/memories/x2`), { payload: bytes(5) }));
  });
  it("lets each person change only their own profile", async () => {
    const profile = { payload: bytes(), updatedAt: now() };
    await assertSucceeds(setDoc(doc(sam, `couples/${C1}/profiles/sam`), profile));
    await assertSucceeds(getDoc(doc(alex, `couples/${C1}/profiles/sam`)));
    await assertFails(setDoc(doc(alex, `couples/${C1}/profiles/sam`), profile));
  });
  it("lets both change the shared settings", async () => {
    for (const db of [alex, sam]) {
      await assertSucceeds(setDoc(doc(db, `couples/${C1}/shared/settings`), { payload: bytes(), updatedAt: now() }));
    }
  });
});

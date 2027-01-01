import { assertFails, assertSucceeds } from "@firebase/rules-unit-testing";
import { collection, deleteDoc, doc, getDoc, getDocs, serverTimestamp, setDoc, updateDoc } from "firebase/firestore";
import { afterAll, beforeAll, beforeEach, describe, it } from "vitest";
import { C1, CLAIMED, ENDED, EXPIRED, WAITING, bytes, createEnv, inMinutes, invite, seed } from "./env.js";

let env, alex, sam, mallory, nobody;
const couple = (db, id) => doc(db, "couples", id);
const claim = (who) => ({ status: "CLAIMED", claimerId: who, claim: bytes() });
const accept = (members = ["alex", "sam"]) => ({ status: "ACTIVE", memberIds: members, grant: bytes() });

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

describe("inviting", () => {
  const ID = "new-aaaaaaaaaaaaaaaaaaaaa";
  it("works for yourself only", async () => {
    await assertSucceeds(setDoc(couple(alex, ID), invite("alex")));
    await assertFails(setDoc(couple(mallory, ID + "2"), invite("alex")));
    await assertFails(setDoc(couple(nobody, ID + "3"), invite("alex")));
  });
  it.each([
    ["with a partner already inside", { memberIds: ["alex", "sam"] }],
    ["already active", { status: "ACTIVE" }],
    ["lasting a day", { expiresAt: inMinutes(1440) }],
    ["with a key already attached", { grant: bytes() }],
  ])("is refused %s", (_, extra) => assertFails(setDoc(couple(alex, ID), invite("alex", extra))));
  it("is refused with a guessable ID", () => assertFails(setDoc(couple(alex, "us"), invite("alex"))));
  it("cannot be listed", async () => {
    await assertFails(getDocs(collection(mallory, "couples")));
  });
});

describe("joining", () => {
  it("runs from invite to couple", async () => {
    await assertSucceeds(getDoc(couple(sam, WAITING)));
    await assertSucceeds(updateDoc(couple(sam, WAITING), claim("sam")));
    await assertSucceeds(updateDoc(couple(alex, WAITING), accept()));
    await assertSucceeds(getDoc(couple(sam, WAITING)));
  });
  it("is refused once claimed, used, ended or expired", async () => {
    for (const id of [CLAIMED, C1, ENDED, EXPIRED]) {
      await assertFails(getDoc(couple(mallory, id)));
      await assertFails(updateDoc(couple(mallory, id), claim("mallory")));
    }
  });
  it("cannot name someone else or let yourself in", async () => {
    await assertFails(updateDoc(couple(mallory, WAITING), claim("sam")));
    await assertFails(updateDoc(couple(mallory, WAITING), { ...claim("mallory"), memberIds: ["alex", "mallory"] }));
    await assertFails(updateDoc(couple(sam, CLAIMED), accept()));
    await assertFails(updateDoc(couple(alex, WAITING), claim("alex")));
  });
  it("lets the inviter accept only the person who claimed", async () => {
    await assertFails(updateDoc(couple(alex, CLAIMED), accept(["alex", "mallory"])));
    await assertFails(updateDoc(couple(alex, CLAIMED), accept(["alex", "sam", "mallory"])));
    await assertFails(updateDoc(couple(alex, WAITING), accept()));
    await assertSucceeds(updateDoc(couple(alex, CLAIMED), accept()));
  });
  it("lets only the inviter withdraw", async () => {
    await assertFails(deleteDoc(couple(sam, CLAIMED)));
    await assertSucceeds(deleteDoc(couple(alex, CLAIMED)));
    await assertFails(deleteDoc(couple(alex, C1)));
  });
});

describe("a couple", () => {
  it("can never change its members", async () => {
    for (const db of [alex, sam, mallory]) {
      await assertFails(updateDoc(couple(db, C1), { memberIds: ["alex", "sam", "mallory"] }));
      await assertFails(updateDoc(couple(db, C1), { memberIds: ["alex", "mallory"] }));
    }
  });
  it("can be ended by either person, for good", async () => {
    await assertFails(updateDoc(couple(mallory, C1), { status: "ENDED" }));
    await assertSucceeds(updateDoc(couple(sam, C1), { status: "ENDED" }));
    await assertFails(updateDoc(couple(alex, C1), { status: "ACTIVE" }));
  });
});

describe("the pointer to your couple", () => {
  it("is private", async () => {
    await assertSucceeds(setDoc(doc(sam, "users/sam"), { coupleId: C1 }));
    await assertFails(getDoc(doc(sam, "users/alex")));
    await assertFails(setDoc(doc(sam, "users/alex"), { coupleId: null }));
    await assertFails(setDoc(doc(sam, "users/sam"), { coupleId: C1, email: "x" }));
  });
});

describe("nudges", () => {
  const nudge = (db, who, at = serverTimestamp()) => setDoc(doc(db, "couples", C1, "nudges", who), { lastSentAt: at });
  it("wait five minutes", async () => {
    await assertSucceeds(nudge(alex, "alex"));
    await assertFails(nudge(alex, "alex"));
    await assertFails(nudge(sam, "sam"));
  });
  it("cannot be sent for the partner or backdated", async () => {
    await assertFails(nudge(sam, "alex"));
    await assertFails(nudge(alex, "alex", inMinutes(-60)));
  });
});

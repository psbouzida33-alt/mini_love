import { assertFails, assertSucceeds } from "@firebase/rules-unit-testing";
import { deleteObject, getBytes, listAll, ref, uploadBytes } from "firebase/storage";
import { afterAll, beforeAll, beforeEach, it } from "vitest";
import { createEnv, seed } from "./env.js";

let env;
const as = (uid) => env.authenticatedContext(uid).storage();
const file = (size = 100) => new Uint8Array(size);
const encrypted = { contentType: "application/octet-stream" };
const PATH = "couples/c1/media/a";

beforeAll(async () => {
  env = await createEnv();
});
beforeEach(async () => {
  await env.clearStorage();
  await env.clearFirestore();
  await seed(env);
  await env.withSecurityRulesDisabled((ctx) => uploadBytes(ref(ctx.storage(), PATH), file(), encrypted));
});
afterAll(() => env.cleanup());

it("lets partners upload and download", async () => {
  await assertSucceeds(uploadBytes(ref(as("alex"), "couples/c1/media/b"), file(), encrypted));
  await assertSucceeds(getBytes(ref(as("sam"), PATH)));
});
it("blocks strangers", async () => {
  await assertFails(getBytes(ref(as("mallory"), PATH)));
  await assertFails(getBytes(ref(env.unauthenticatedContext().storage(), PATH)));
  await assertFails(uploadBytes(ref(as("mallory"), "couples/c1/media/c"), file(), encrypted));
});
it("blocks replacing, deleting and listing files", async () => {
  await assertFails(uploadBytes(ref(as("alex"), PATH), file(), encrypted));
  await assertFails(deleteObject(ref(as("alex"), PATH)));
  await assertFails(listAll(ref(as("alex"), "couples/c1/media")));
});
it("blocks unencrypted types and ended pairings", async () => {
  await assertFails(uploadBytes(ref(as("alex"), "couples/c1/media/d"), file(), { contentType: "image/jpeg" }));
  await assertFails(uploadBytes(ref(as("alex"), "couples/old/media/e"), file(), encrypted));
});

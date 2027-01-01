import { defineConfig } from "vitest/config";

// The test files share one emulator, so they must not run at the same time.
export default defineConfig({ test: { fileParallelism: false, testTimeout: 20000, hookTimeout: 30000 } });

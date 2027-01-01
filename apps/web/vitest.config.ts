import path from "node:path";
import react from "@vitejs/plugin-react";
import { defineConfig } from "vitest/config";

export default defineConfig({
  plugins: [react()],
  resolve: {
    alias: {
      "@": path.resolve(__dirname, "./src"),
    },
  },
  test: {
    environment: "jsdom",
    globals: true,
    // Left out by default, which also empties the addresses of `?url` imports.
    css: { include: /\/landing-[^/]*\.css/ },
    setupFiles: "./src/test/setup.ts",
  },
});

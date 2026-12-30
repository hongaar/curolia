import react from "@vitejs/plugin-react";
import path from "node:path";
import { defineConfig } from "vite";

/**
 * Builds the page the content editor at /admin shows beside its form. It is a
 * build of its own, so that it cannot change how the app's files are split.
 */
export default defineConfig({
  root: path.resolve(import.meta.dirname, "cms-preview"),
  base: "/cms-preview/",
  publicDir: false,
  plugins: [react()],
  build: {
    outDir: path.resolve(import.meta.dirname, "dist/cms-preview"),
    emptyOutDir: true,
  },
});

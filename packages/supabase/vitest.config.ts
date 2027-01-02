import { defineConfig } from "vitest/config";

export default defineConfig({
  test: {
    include: [
      "../plugins/*/supabase/functions/**/*.test.ts",
      "scripts/**/*.test.ts",
      "supabase/functions/link-metadata/**/*.test.ts",
      "supabase/functions/push-dispatch/**/*.test.ts",
      "supabase/functions/storage-cleanup/**/*.test.ts",
      "supabase/functions/delete-account/**/*.test.ts",
    ],
  },
});

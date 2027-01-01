import js from "@eslint/js";
import reactHooks from "eslint-plugin-react-hooks";
import reactRefresh from "eslint-plugin-react-refresh";
import { defineConfig, globalIgnores } from "eslint/config";
import globals from "globals";
import tseslint from "typescript-eslint";

export default defineConfig([
  globalIgnores(["dist", "**/*.d.ts"]),
  {
    files: ["**/*.{ts,tsx}"],
    ignores: ["**/*.d.ts"],
    extends: [
      js.configs.recommended,
      tseslint.configs.recommended,
      reactHooks.configs.flat.recommended,
      reactRefresh.configs.vite,
    ],
    languageOptions: {
      globals: globals.browser,
    },
    rules: {
      "react-refresh/only-export-components": [
        "error",
        { allowConstantExport: true },
      ],
      "no-restricted-syntax": [
        "error",
        {
          selector:
            "JSXAttribute[name.name='className'] > Literal, JSXAttribute[name.name='className'] > TemplateLiteral",
          message:
            "Use @curolia/ui components and layout props instead of inline className strings in apps/web.",
        },
        {
          selector:
            "MemberExpression[object.name='supabase'][property.name='storage']",
          message:
            "Use `images` from @/lib/image-storage, so that the storage provider can be replaced.",
        },
      ],
    },
  },
  {
    files: ["src/ssr/**/*.{ts,tsx}"],
    rules: {
      "react-refresh/only-export-components": "off",
    },
  },
  {
    files: ["api/**/*.ts", "scripts/**/*.mjs"],
    languageOptions: {
      globals: globals.node,
    },
  },
]);

import { afterEach, beforeAll, beforeEach, expect, it, vi } from "vitest";

const db = vi.hoisted(() => ({ tokenRow: null as unknown }));

vi.mock("jsr:@supabase/functions-js/edge-runtime.d.ts", () => ({}));
vi.mock("jsr:@supabase/supabase-js@2", () => ({
  createClient: () => {
    const query = {
      select: () => query,
      eq: () => query,
      maybeSingle: () => Promise.resolve({ data: db.tokenRow, error: null }),
    };
    return {
      auth: {
        getClaims: () =>
          Promise.resolve({ data: { claims: { sub: "user-1" } }, error: null }),
      },
      from: () => query,
    };
  },
}));

const ENV: Record<string, string> = {
  SUPABASE_URL: "http://supabase.test",
  SUPABASE_PUBLISHABLE_KEYS: '{"default":"publishable"}',
  SUPABASE_SECRET_KEYS: '{"default":"secret"}',
  PLUGIN_OAUTH_ENCRYPTION_KEY: btoa("k".repeat(32)),
};

const GOOGLE_ERROR = {
  error: {
    code: 403,
    status: "PERMISSION_DENIED",
    message: "Photos Picker API is disabled in project 1234.",
  },
};

let handler: (req: Request) => Promise<Response>;

async function encrypt(plain: string): Promise<Uint8Array> {
  const key = await crypto.subtle.importKey(
    "raw",
    new TextEncoder().encode("k".repeat(32)),
    "AES-GCM",
    false,
    ["encrypt"],
  );
  const iv = new Uint8Array(12);
  const ct = await crypto.subtle.encrypt(
    { name: "AES-GCM", iv },
    key,
    new TextEncoder().encode(plain),
  );
  return new Uint8Array([...iv, ...new Uint8Array(ct)]);
}

function post(body: unknown): Promise<Response> {
  return handler(
    new Request("http://functions.test/google-photos", {
      method: "POST",
      headers: { Authorization: "Bearer jwt" },
      body: JSON.stringify(body),
    }),
  );
}

beforeAll(async () => {
  vi.stubGlobal("Deno", {
    env: { get: (name: string) => ENV[name] },
    serve: (fn: typeof handler) => {
      handler = fn;
    },
  });
  await import("./index.ts");
  db.tokenRow = {
    refresh_token_ciphertext: await encrypt("refresh-token"),
    access_token_ciphertext: await encrypt("access-token"),
    access_token_expires_at: new Date(Date.now() + 3_600_000).toISOString(),
  };
});

beforeEach(() => {
  vi.spyOn(console, "error").mockImplementation(() => {});
  vi.spyOn(globalThis, "fetch").mockImplementation(() =>
    Promise.resolve(Response.json(GOOGLE_ERROR, { status: 403 })),
  );
});

afterEach(() => {
  vi.restoreAllMocks();
});

it("logs Google's error but does not return it when creating a picker session fails", async () => {
  const res = await post({ action: "picker_create" });

  expect(res.status).toBe(502);
  expect(await res.json()).toEqual({
    error: "picker_session_create_failed",
    message: "Could not open Google Photos. Try again later.",
  });
  expect(console.error).toHaveBeenCalledWith(
    "picker sessions.create failed",
    403,
    GOOGLE_ERROR,
  );
});

it("logs Google's error but does not return it when reading a picker session fails", async () => {
  const res = await post({ action: "picker_session", sessionId: "session-1" });

  expect(res.status).toBe(502);
  expect(await res.json()).toEqual({
    error: "picker_session_failed",
    message: "Could not check your Google Photos selection. Try again later.",
  });
  expect(console.error).toHaveBeenCalledWith(
    "picker sessions.get failed",
    403,
    GOOGLE_ERROR,
  );
});

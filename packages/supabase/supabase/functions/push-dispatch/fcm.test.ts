import { generateKeyPairSync, verify } from "node:crypto";
import { afterEach, describe, expect, it, vi } from "vitest";
import { accessToken, type PushRow, send } from "./fcm.ts";

const row: PushRow = {
  id: "row",
  token: "installation",
  title: "New follower",
  body: null,
  payload: { notification_id: "n1", action_path: "/ann" },
};

function answer(status: number, body: unknown) {
  const fetch = vi.fn(async (_url: string, _init: RequestInit) =>
    Response.json(body, { status }),
  );
  vi.stubGlobal("fetch", fetch);
  return fetch;
}

afterEach(() => vi.unstubAllGlobals());

describe("accessToken", () => {
  it("signs in with a request that carries the account's signature", async () => {
    const { privateKey, publicKey } = generateKeyPairSync("rsa", {
      modulusLength: 2048,
    });
    const fetch = answer(200, { access_token: "token" });
    const account = {
      project_id: "curolia",
      client_email: "push@curolia.iam.gserviceaccount.com",
      private_key: privateKey.export({
        type: "pkcs8",
        format: "pem",
      }) as string,
    };
    expect(await accessToken(account, 1000)).toBe("token");

    const form = fetch.mock.calls[0][1].body as URLSearchParams;
    const [header, claims, signature] = form.get("assertion")!.split(".");
    expect(JSON.parse(Buffer.from(claims, "base64url").toString())).toEqual({
      iss: account.client_email,
      scope: "https://www.googleapis.com/auth/firebase.messaging",
      aud: "https://oauth2.googleapis.com/token",
      iat: 1000,
      exp: 4600,
    });
    expect(
      verify(
        "sha256",
        Buffer.from(`${header}.${claims}`),
        publicKey,
        Buffer.from(signature, "base64url"),
      ),
    ).toBe(true);
  });
});

describe("send", () => {
  it("addresses the phone and passes what a tap opens", async () => {
    const fetch = answer(200, { name: "projects/curolia/messages/1" });
    expect(await send("curolia", "token", row)).toEqual({ outcome: "sent" });
    const [url, init] = fetch.mock.calls[0];
    expect(url).toBe(
      "https://fcm.googleapis.com/v1/projects/curolia/messages:send",
    );
    expect(JSON.parse(init.body as string).message).toMatchObject({
      fid: "installation",
      notification: { title: "New follower", body: "" },
      data: { notification_id: "n1", action_path: "/ann" },
    });
  });

  it.each([
    [404, { error: { details: [{ errorCode: "UNREGISTERED" }] } }, "gone"],
    [404, { error: { status: "NOT_FOUND" } }, "refused"],
    [400, { error: { status: "INVALID_ARGUMENT" } }, "refused"],
    [403, { error: { status: "PERMISSION_DENIED" } }, "retry"],
    [429, { error: { status: "RESOURCE_EXHAUSTED" } }, "retry"],
    [503, { error: { status: "UNAVAILABLE" } }, "retry"],
  ])("%i %j is %s", async (status, body, outcome) => {
    answer(status, body);
    expect(await send("curolia", "token", row)).toMatchObject({ outcome });
  });

  it("tries again when Firebase cannot be reached", async () => {
    vi.stubGlobal("fetch", vi.fn().mockRejectedValue(new Error("offline")));
    expect(await send("curolia", "token", row)).toMatchObject({
      outcome: "retry",
    });
  });
});

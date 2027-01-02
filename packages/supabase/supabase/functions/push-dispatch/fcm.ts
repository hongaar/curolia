/** The parts of a Firebase service account's JSON key that sending needs. */
export type ServiceAccount = {
  project_id: string;
  client_email: string;
  private_key: string;
};

export type PushRow = {
  id: string;
  /** The app's Firebase installation id. */
  token: string;
  title: string;
  body: string | null;
  payload: Record<string, string>;
};

/** `gone`: the app was removed from that phone, or the person signed out there. */
export type SendResult =
  | { outcome: "sent" }
  | { outcome: "gone" | "refused" | "retry"; error: string };

const TOKEN_URL = "https://oauth2.googleapis.com/token";
const SCOPE = "https://www.googleapis.com/auth/firebase.messaging";

function base64Url(data: string | ArrayBuffer): string {
  const bytes =
    typeof data === "string"
      ? new TextEncoder().encode(data)
      : new Uint8Array(data);
  return btoa(String.fromCharCode(...bytes))
    .replaceAll("+", "-")
    .replaceAll("/", "_")
    .replaceAll("=", "");
}

/** Signs in as the service account; the answer is good for an hour. */
export async function accessToken(
  account: ServiceAccount,
  nowSeconds = Math.floor(Date.now() / 1000),
): Promise<string> {
  const der = Uint8Array.from(
    atob(account.private_key.replace(/-----[^-]+-----|\s/g, "")),
    (char) => char.charCodeAt(0),
  );
  const key = await crypto.subtle.importKey(
    "pkcs8",
    der,
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"],
  );
  const claims = {
    iss: account.client_email,
    scope: SCOPE,
    aud: TOKEN_URL,
    iat: nowSeconds,
    exp: nowSeconds + 3600,
  };
  const unsigned = `${base64Url(JSON.stringify({ alg: "RS256", typ: "JWT" }))}.${base64Url(JSON.stringify(claims))}`;
  const signature = await crypto.subtle.sign(
    "RSASSA-PKCS1-v1_5",
    key,
    new TextEncoder().encode(unsigned),
  );
  const response = await fetch(TOKEN_URL, {
    method: "POST",
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion: `${unsigned}.${base64Url(signature)}`,
    }),
  });
  if (!response.ok) {
    throw new Error(
      `Google sign-in failed (${response.status}): ${await response.text()}`,
    );
  }
  return ((await response.json()) as { access_token: string }).access_token;
}

/** Sends one message with Firebase's HTTP v1 API. */
export async function send(
  projectId: string,
  token: string,
  row: PushRow,
): Promise<SendResult> {
  let response: Response;
  try {
    response = await fetch(
      `https://fcm.googleapis.com/v1/projects/${projectId}/messages:send`,
      {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify({
          message: {
            fid: row.token,
            notification: { title: row.title, body: row.body ?? "" },
            data: row.payload,
            android: {
              priority: "HIGH",
              // Like the outbox: a day later it is old news.
              ttl: "86400s",
              // A message that is sent twice shows once.
              notification: { tag: row.payload.notification_id },
            },
          },
        }),
      },
    );
  } catch (error) {
    return { outcome: "retry", error: String(error) };
  }
  if (response.ok) {
    await response.body?.cancel();
    return { outcome: "sent" };
  }
  const answer = await response.text();
  const error = `Firebase answered ${response.status}: ${answer.slice(0, 500)}`;
  if (answer.includes('"UNREGISTERED"')) return { outcome: "gone", error };
  // 401 and 403 point to our own settings, which someone may put right within the day.
  const refused = response.status === 400 || response.status === 404;
  return { outcome: refused ? "refused" : "retry", error };
}

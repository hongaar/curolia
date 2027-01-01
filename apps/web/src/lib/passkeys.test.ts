// @vitest-environment jsdom
import { afterEach, describe, expect, it, vi } from "vitest";

const native = vi.hoisted(() => ({ app: false }));
vi.mock("@capacitor/core", () => ({
  Capacitor: { isNativePlatform: () => native.app },
}));

import { passkeyErrorMessage, passkeysAvailable } from "./passkeys";

function failure(name: string, code?: string) {
  return Object.assign(new Error("technical"), { name, code });
}

describe("passkeysAvailable", () => {
  afterEach(() => {
    native.app = false;
    vi.unstubAllGlobals();
  });

  it("needs a browser that knows passkeys", () => {
    expect(passkeysAvailable()).toBe(false);
    vi.stubGlobal("PublicKeyCredential", class {});
    expect(passkeysAvailable()).toBe(true);
  });

  it("leaves them out of the mobile apps", () => {
    vi.stubGlobal("PublicKeyCredential", class {});
    native.app = true;
    expect(passkeysAvailable()).toBe(false);
  });
});

describe("passkeyErrorMessage", () => {
  it("says nothing when the person closed the passkey window", () => {
    const closed = failure(
      "NotAllowedError",
      "ERROR_PASSTHROUGH_SEE_CAUSE_PROPERTY",
    );
    expect(passkeyErrorMessage(closed, "signIn")).toBeNull();
  });

  it("explains a passkey that was removed", () => {
    const removed = failure("AuthApiError", "webauthn_credential_not_found");
    expect(passkeyErrorMessage(removed, "signIn")).toMatch(/no longer belongs/);
  });

  it("never shows the technical message", () => {
    expect(passkeyErrorMessage(failure("AuthApiError"), "add")).toBe(
      "We couldn't add a passkey. Please try again.",
    );
  });
});

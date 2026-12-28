import { Capacitor, registerPlugin } from "@capacitor/core";

const TestDevice = registerPlugin<{
  isTestDevice(): Promise<{ value: boolean }>;
}>("TestDevice");

/**
 * Google Play tests every uploaded Android build with a robot that signs up with
 * made-up addresses. Those emails bounce, so nothing that sends one may run there.
 * Any doubt counts as a real device, so that nobody is kept from signing up.
 */
export async function isTestDevice(): Promise<boolean> {
  if (Capacitor.getPlatform() !== "android") return false;
  try {
    return (await TestDevice.isTestDevice()).value;
  } catch {
    return false;
  }
}

export function testDeviceError(): Error {
  return new Error("Emails are turned off on test devices.");
}

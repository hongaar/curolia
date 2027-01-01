import * as Sentry from "@sentry/react";
import type { ErrorInfo } from "react";

const dsn = import.meta.env.VITE_BUGSINK_DSN?.trim();

const PII_HEADER_PARTS = ["forwarded", "-ip", "remote-", "via", "-user"];

let initialized = false;

export function isBugsinkEnabled(): boolean {
  return Boolean(dsn);
}

export function initBugsink(): void {
  if (!dsn || initialized || typeof window === "undefined") {
    return;
  }

  Sentry.init({
    dsn,
    release: `curolia@${import.meta.env.VITE_APP_VERSION}`,
    environment: import.meta.env.PROD ? "production" : "development",
    tracesSampleRate: 0,
    sendClientReports: false,
    // Sentry 11 collects user info and request data by default; keep the v10
    // behaviour.
    dataCollection: {
      userInfo: false,
      cookies: false,
      httpHeaders: {
        request: { deny: PII_HEADER_PARTS },
        response: { deny: PII_HEADER_PARTS },
      },
      httpBodies: [],
      urlQueryParams: { deny: PII_HEADER_PARTS },
      genAI: { inputs: false, outputs: false },
      databaseQueryData: false,
      queues: false,
      graphQL: { document: true, variables: false },
    },
  });

  initialized = true;
}

export function reportAppError(
  error: Error,
  errorInfo: ErrorInfo,
  context?: string,
): void {
  console.error(context ?? "App error", error, errorInfo);
  if (initialized) {
    Sentry.captureReactException(error, errorInfo);
  }
}

/** Undefined without Bugsink, so that React writes the error to the console. */
export function bugsinkReactErrorHandler():
  ((error: unknown, errorInfo: ErrorInfo) => void) | undefined {
  if (!dsn) return undefined;
  return Sentry.reactErrorHandler();
}

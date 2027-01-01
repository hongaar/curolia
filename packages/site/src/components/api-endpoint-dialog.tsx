import {
  Dialog,
  DialogBody,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
} from "@curolia/ui/dialog";
import type * as React from "react";

import { describeEndpoint, type ApiField } from "../lib/api-endpoint-details";
import type { ApiEndpoint } from "../lib/api-reference";
import styles from "./api-endpoint-dialog.module.css";

function Pre({ children }: { children: React.ReactNode }) {
  return <pre className={styles.pre}>{children}</pre>;
}

function Section({
  title,
  children,
}: {
  title: string;
  children: React.ReactNode;
}) {
  return (
    <section className={styles.section}>
      <h3 className={styles.sectionTitle}>{title}</h3>
      {children}
    </section>
  );
}

function FieldTable({ rows }: { rows: ApiField[] }) {
  if (!rows.length) return null;
  return (
    <table className={styles.table}>
      <thead>
        <tr>
          <th>Name</th>
          <th>Type</th>
          <th>Description</th>
        </tr>
      </thead>
      <tbody>
        {rows.map((r) => (
          <tr key={r.name}>
            <td>
              <code className={styles.code}>{r.name}</code>
              {r.required ? (
                <span className={styles.required}> required</span>
              ) : null}
            </td>
            <td className={styles.muted}>{r.type}</td>
            <td className={styles.muted}>{r.description ?? ""}</td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}

/** Request/response reference for one OpenAPI operation. */
export function ApiEndpointDialog({
  endpoint,
  baseUrl,
  onOpenChange,
}: {
  endpoint: ApiEndpoint | null;
  baseUrl: string;
  onOpenChange: (open: boolean) => void;
}) {
  const details = endpoint ? describeEndpoint(endpoint, baseUrl) : null;

  return (
    <Dialog open={endpoint !== null} onOpenChange={onOpenChange}>
      <DialogContent size="wide">
        <DialogHeader>
          <DialogTitle>
            <span className={styles.method}>{endpoint?.method}</span>{" "}
            <code className={styles.code}>{endpoint?.path}</code>
          </DialogTitle>
          <DialogDescription>{details?.summary}</DialogDescription>
        </DialogHeader>
        {details ? (
          <DialogBody>
            <Section title="Example request">
              <Pre>{details.request}</Pre>
            </Section>

            {details.parameters.length ? (
              <Section title="Parameters">
                <FieldTable rows={details.parameters} />
              </Section>
            ) : null}

            {details.body ? (
              <Section title="Request body">
                <FieldTable rows={details.body.fields} />
                <Pre>{details.body.example}</Pre>
              </Section>
            ) : null}

            <Section title="Responses">
              {details.responses.map(({ status, description, example }) => (
                <div key={status} className={styles.response}>
                  <p className={styles.responseHead}>
                    <code className={styles.code}>{status}</code>{" "}
                    <span className={styles.muted}>{description}</span>
                  </p>
                  {example ? <Pre>{example}</Pre> : null}
                </div>
              ))}
              <Pre>{details.errorExample}</Pre>
            </Section>
          </DialogBody>
        ) : null}
      </DialogContent>
    </Dialog>
  );
}

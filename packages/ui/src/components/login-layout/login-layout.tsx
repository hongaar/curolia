import type * as React from "react";
import { Link } from "react-router-dom";

import { ArrowLeft } from "lucide-react";
import { cn } from "../../lib/utils";
import { Checkbox } from "../checkbox";
import { FloatingPanel } from "../floating-panel";
import { Stack } from "../stack";
import { TabsContent } from "../tabs";
import { Text } from "../text";
import styles from "./login-layout.module.css";

export type LoginLayoutProps = {
  children: React.ReactNode;
  backdropStyle?: React.CSSProperties;
  /** Only the panel, for a page that brings its own surroundings. */
  embedded?: boolean;
};

export function LoginLayout({
  children,
  backdropStyle,
  embedded = false,
}: LoginLayoutProps) {
  if (embedded) {
    return (
      <FloatingPanel padding="lg" elevated className={styles.panel}>
        {children}
      </FloatingPanel>
    );
  }
  return (
    <div className={styles.page}>
      <div className={styles.backdrop} style={backdropStyle} aria-hidden />
      <FloatingPanel padding="lg" elevated className={styles.panel}>
        {children}
      </FloatingPanel>
    </div>
  );
}

export function LoginHeader({
  title = "Curolia",
  subtitle = "Sign in to view your maps.",
}: {
  title?: string;
  subtitle?: string;
}) {
  return (
    <div className={styles.header}>
      <Text
        as="h1"
        variant={["display", "titleLg", "center"]}
        className={styles.headerTitle}
      >
        {title}
      </Text>
      <Text variant={["muted", "center"]} className={styles.headerSubtitle}>
        {subtitle}
      </Text>
    </div>
  );
}

export function LoginForm({
  onSubmit,
  children,
  className,
}: {
  onSubmit: React.FormEventHandler<HTMLFormElement>;
  children: React.ReactNode;
  className?: string;
}) {
  return (
    <form onSubmit={onSubmit} className={className} noValidate>
      <Stack gap="md">{children}</Stack>
    </form>
  );
}

export function LoginField({ children }: { children: React.ReactNode }) {
  return <div className={styles.field}>{children}</div>;
}

export function LoginFieldLabelRow({
  children,
}: {
  children: React.ReactNode;
}) {
  return <div className={styles.fieldLabelRow}>{children}</div>;
}

export function LoginFormLink({
  to,
  children,
  className,
}: {
  to: string;
  children: React.ReactNode;
  className?: string;
}) {
  return (
    <Link to={to} className={cn(styles.formLink, className)}>
      {children}
    </Link>
  );
}

/** A box to tick before the form may be sent, such as agreeing to the terms. */
export function LoginConsent({
  checked,
  onCheckedChange,
  disabled,
  children,
}: {
  checked: boolean;
  onCheckedChange: (checked: boolean) => void;
  disabled?: boolean;
  children: React.ReactNode;
}) {
  return (
    <label className={styles.consent}>
      <Checkbox
        checked={checked}
        disabled={disabled}
        onCheckedChange={(next) => onCheckedChange(next === true)}
      />
      <span>{children}</span>
    </label>
  );
}

/** A link inside `LoginConsent` to the text that is agreed to. */
export function LoginConsentLink({
  href,
  newTab = true,
  children,
}: {
  href: string;
  /** Opens beside the form, so what was typed stays. */
  newTab?: boolean;
  children: React.ReactNode;
}) {
  return (
    <a
      href={href}
      className={styles.consentLink}
      {...(newTab ? { target: "_blank", rel: "noreferrer" } : {})}
    >
      {children}
    </a>
  );
}

export function LoginError({ children }: { children: React.ReactNode }) {
  return <p className={styles.error}>{children}</p>;
}

export function LoginActions({ children }: { children: React.ReactNode }) {
  return <div className={styles.actions}>{children}</div>;
}

export function LoginActionsSecondaryLink({
  to,
  children,
}: {
  to: string;
  children: React.ReactNode;
}) {
  return (
    <LoginFormLink to={to} className={styles.actionsSecondaryLink}>
      {children}
    </LoginFormLink>
  );
}

export function LoginTabPanel({
  value,
  onSubmit,
  children,
}: {
  value: string;
  onSubmit: React.FormEventHandler<HTMLFormElement>;
  children: React.ReactNode;
}) {
  return (
    <TabsContent value={value}>
      <LoginForm onSubmit={onSubmit} className={styles.tabFormSection}>
        {children}
      </LoginForm>
    </TabsContent>
  );
}

export function LoginFooterNote({ children }: { children: React.ReactNode }) {
  return <p className={styles.footerNote}>{children}</p>;
}

export function LoginFooterLink({
  to = "/",
  children = (
    <>
      <ArrowLeft aria-hidden size={16} /> Back to homepage
    </>
  ),
}: {
  to?: string;
  children?: React.ReactNode;
}) {
  return (
    <Link to={to} className={styles.footerLink}>
      {children}
    </Link>
  );
}

export function LoginInlineCode({ children }: { children: React.ReactNode }) {
  return <code className={styles.inlineCode}>{children}</code>;
}

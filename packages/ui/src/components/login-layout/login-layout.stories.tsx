import type { Meta, StoryObj } from "@storybook/react";
import { useState } from "react";
import { withMemoryRouter } from "../../storybook/decorators";
import { componentStoryMeta, storyDocs } from "../../storybook/docs";
import { Button } from "../button";
import { Input } from "../input";
import { Label } from "../label";
import { Tabs, TabsList, TabsTrigger } from "../tabs";
import {
  LoginActions,
  LoginConsent,
  LoginConsentLink,
  LoginField,
  LoginFooterLink,
  LoginFooterNote,
  LoginForm,
  LoginHeader,
  LoginInlineCode,
  LoginLayout,
  LoginTabPanel,
} from "./login-layout";

const meta = {
  title: "Login Layout",
  ...componentStoryMeta(
    `Centered login/sign-up card with segmented tabs.`,
    `Wrap content in \`LoginLayout\`, add \`LoginHeader\`, \`TabsList variant="filled"\` / \`TabsTrigger\`, and \`LoginTabPanel\` per tab.`,
  ),
  component: LoginLayout,
  decorators: [withMemoryRouter],
} satisfies Meta;

export default meta;
type Story = StoryObj;

function ConsentDemo() {
  const [agreed, setAgreed] = useState(false);
  return (
    <LoginConsent checked={agreed} onCheckedChange={setAgreed}>
      I agree to the <LoginConsentLink href="/terms">Terms</LoginConsentLink>{" "}
      and the{" "}
      <LoginConsentLink href="/privacy">Privacy Policy</LoginConsentLink>.
    </LoginConsent>
  );
}

export const Default: Story = {
  parameters: storyDocs(
    "Login card with sign-in tab and email field. The sign-up tab asks to agree to the terms with `LoginConsent`.",
  ),
  render: () => (
    <LoginLayout>
      <LoginHeader />
      <Tabs defaultValue="signin">
        <TabsList variant="filled">
          <TabsTrigger value="signin">Sign in</TabsTrigger>
          <TabsTrigger value="signup">Sign up</TabsTrigger>
        </TabsList>
        <LoginTabPanel
          value="signin"
          onSubmit={(event) => event.preventDefault()}
        >
          <LoginField>
            <Label htmlFor="story-login-email">Email</Label>
            <Input
              id="story-login-email"
              type="email"
              placeholder="you@example.com"
            />
          </LoginField>
          <LoginActions>
            <Button type="submit">Sign in</Button>
          </LoginActions>
          <LoginFooterNote>
            Local dev? Use <LoginInlineCode>demo@curolia.app</LoginInlineCode>
          </LoginFooterNote>
        </LoginTabPanel>
        <LoginTabPanel
          value="signup"
          onSubmit={(event) => event.preventDefault()}
        >
          <LoginField>
            <Label htmlFor="story-login-signup-email">Email</Label>
            <Input id="story-login-signup-email" type="email" />
          </LoginField>
          <ConsentDemo />
          <LoginActions>
            <Button type="submit">Sign up</Button>
          </LoginActions>
        </LoginTabPanel>
      </Tabs>
    </LoginLayout>
  ),
};

export const Embedded: Story = {
  parameters: storyDocs(
    "Only the card, for a page that brings its own background and header.",
  ),
  render: () => (
    <LoginLayout embedded>
      <LoginHeader />
      <LoginActions>
        <Button type="button">Sign in</Button>
      </LoginActions>
    </LoginLayout>
  ),
};

export const WithoutTabs: Story = {
  parameters: storyDocs("A single form, such as forgot password."),
  render: () => (
    <LoginLayout embedded>
      <LoginHeader
        title="Forgot your password?"
        subtitle="Enter your email and we will send you a link to reset your password."
      />
      <LoginForm onSubmit={(event) => event.preventDefault()}>
        <LoginField>
          <Label htmlFor="story-login-forgot-email">Email</Label>
          <Input id="story-login-forgot-email" type="email" />
        </LoginField>
        <LoginActions>
          <Button type="submit">Send reset link</Button>
        </LoginActions>
      </LoginForm>
      <LoginFooterLink to="/login">Back to sign in</LoginFooterLink>
    </LoginLayout>
  ),
};

export const MessageOnly: Story = {
  parameters: storyDocs("The outcome of a form: the header says it all."),
  render: () => (
    <LoginLayout embedded>
      <LoginHeader
        title="Check your inbox"
        subtitle="If an account exists for that email, we sent a password reset link."
      />
      <LoginFooterLink to="/login">Back to sign in</LoginFooterLink>
    </LoginLayout>
  ),
};

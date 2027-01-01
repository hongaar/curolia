import { Turnstile, type TurnstileInstance } from "@marsidev/react-turnstile";
import { useTheme } from "next-themes";
import { useState, type Ref } from "react";

type CaptchaWidgetProps = {
  ref: Ref<TurnstileInstance>;
  siteKey: string;
  /** Told when Cloudflare starts to want a click, and when it has had it. */
  onNeedsClick: (needsClick: boolean) => void;
};

/** Checks visitors in the background and only shows itself when Cloudflare wants a click. */
export default function CaptchaWidget({
  ref,
  siteKey,
  onNeedsClick,
}: CaptchaWidgetProps) {
  const { resolvedTheme } = useTheme();
  const [visible, setVisible] = useState(false);

  return (
    <Turnstile
      ref={ref}
      siteKey={siteKey}
      options={{
        appearance: "interaction-only",
        size: "flexible",
        theme: resolvedTheme === "dark" ? "dark" : "light",
      }}
      // Without an interaction the widget is empty and must not take up space.
      style={visible ? { marginTop: "1rem" } : { height: 0 }}
      onBeforeInteractive={() => {
        setVisible(true);
        onNeedsClick(true);
      }}
      onAfterInteractive={() => onNeedsClick(false)}
    />
  );
}

import type { LandingPrint } from "../content/landing-types";
import textPrintsHref from "../styles/landing-text-prints.css?url";
import { Print } from "./landing-sections";

/** Class for the `main` that `TextPrints` stands in. */
export const TEXT_PRINTS_MAIN = "lx-text-main";

/** Up to two photos beside the text of a page, where there is room. */
export function TextPrints({ prints }: { prints?: LandingPrint[] }) {
  const shown = (prints ?? []).filter((print) => print?.src).slice(0, 2);
  if (shown.length === 0) return null;
  return (
    <>
      <link rel="stylesheet" href={textPrintsHref} precedence="default" />
      <div className="lx-text-prints">
        {shown.map((print, index) => (
          <Print key={print.src} print={print} index={index} />
        ))}
      </div>
    </>
  );
}

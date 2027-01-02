import { Fragment } from "react";

import type { PhotoCredit } from "../content/landing-types";

/** The colour of the text around a link in the footer. */
const LINK_STYLE = { color: "inherit" };

/** Names the makers of the Unsplash photos on a page. */
export function PhotoCredits({ credits }: { credits: PhotoCredit[] }) {
  if (credits.length === 0) return null;
  return (
    <p>
      Also photos by{" "}
      {credits.map(({ name, profile }, index) => (
        <Fragment key={name}>
          {index === 0 ? "" : index === credits.length - 1 ? " and " : ", "}
          <a
            href={profile}
            style={LINK_STYLE}
            target="_blank"
            rel="noopener noreferrer"
          >
            {name}
          </a>
        </Fragment>
      ))}{" "}
      on{" "}
      <a
        href="https://unsplash.com"
        style={LINK_STYLE}
        target="_blank"
        rel="noopener noreferrer"
      >
        Unsplash
      </a>
      .
    </p>
  );
}

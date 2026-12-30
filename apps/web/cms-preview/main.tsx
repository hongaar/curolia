/**
 * The page the content editor at `/admin` shows beside its form. It is a page
 * of its own, so nothing of it is loaded by visitors of the site.
 */
import { CmsPreview } from "@curolia/site/cms";
import "@curolia/ui/styles";
import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { MemoryRouter } from "react-router-dom";

const rootEl = document.getElementById("root");
if (!rootEl) {
  throw new Error("Missing #root element");
}

createRoot(rootEl).render(
  <StrictMode>
    <MemoryRouter>
      <CmsPreview />
    </MemoryRouter>
  </StrictMode>,
);

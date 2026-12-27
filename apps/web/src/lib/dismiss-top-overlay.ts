/** Overlays that close on Escape. The bottom sheet has its own history entry. */
const OPEN_OVERLAY_SELECTOR = [
  '[data-slot="photo-lightbox"]',
  '[data-slot="dialog-content"][data-open]',
  '[data-slot="sheet-content"][data-open]',
  '[data-slot="popover-content"][data-open]',
  '[data-slot="dropdown-menu-content"][data-open]',
  '[data-slot="dropdown-menu-sub-content"][data-open]',
  '[data-slot="select-content"][data-open]',
].join(",");

/**
 * Closes the photo, dialog or menu that is open on top of the page, the way
 * Escape does. Returns false when there is none.
 */
export function dismissTopOverlay(): boolean {
  if (!document.querySelector(OPEN_OVERLAY_SELECTOR)) return false;
  (document.activeElement ?? document.body).dispatchEvent(
    new KeyboardEvent("keydown", {
      key: "Escape",
      code: "Escape",
      bubbles: true,
      cancelable: true,
    }),
  );
  return true;
}

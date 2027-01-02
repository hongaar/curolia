/** Asks the person about one form's edits; runs `leave` once they give them up. */
type Ask = (leave: () => void) => void;

/** The forms with edits that are not saved, the one that changed last at the end. */
const forms: Ask[] = [];

/** Has the browser ask, in its own words, before the tab closes or reloads. */
function onBeforeUnload(event: BeforeUnloadEvent) {
  event.preventDefault();
}

/** Registers a form with unsaved edits. Returns a function that takes it out again. */
export function addUnsavedForm(ask: Ask): () => void {
  if (forms.length === 0) {
    window.addEventListener("beforeunload", onBeforeUnload);
  }
  forms.push(ask);
  return () => {
    const index = forms.indexOf(ask);
    if (index < 0) return;
    forms.splice(index, 1);
    if (forms.length === 0) {
      window.removeEventListener("beforeunload", onBeforeUnload);
    }
  };
}

export function hasUnsavedEdits(): boolean {
  return forms.length > 0;
}

/** Runs `leave` at once, or after the person gave up the edits that would be lost. */
export function leaveUnsavedEdits(leave: () => void) {
  const ask = forms.at(-1);
  if (!ask) {
    leave();
    return;
  }
  // Another form may have edits too, so this looks again.
  ask(() => leaveUnsavedEdits(leave));
}

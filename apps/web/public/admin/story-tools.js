/* global CMS */
// Additions to the content editor for stories: a new story can be pulled from
// a public pin, and its photos are kept in a list that can copy the pin's.
// Written without a build step, with the React that the editor brings.

/** Pins live in production, also when the editor is opened on staging. */
const PIN_STORY_URL = "https://curolia.com/api/pin-story";
const SITE = "https://curolia.com";
/** Photos are stored no larger than this, which is plenty for a print. */
const MAX_PHOTO_PX = 1400;

const { React } = CMS;
const h = React.createElement;

async function fetchPinStory(pinUrl) {
  const response = await fetch(
    `${PIN_STORY_URL}?url=${encodeURIComponent(pinUrl)}`,
  );
  const answer = await response.json().catch(() => null);
  if (!response.ok || !answer) {
    throw new Error(answer?.error ?? "The pin could not be read.");
  }
  return answer;
}

/** A copy of the photo at `url`, scaled down and saved as JPEG. */
async function downloadPhoto(url) {
  const response = await fetch(url);
  if (!response.ok) throw new Error(`Photo answered ${response.status}`);
  const bitmap = await createImageBitmap(await response.blob());
  const scale = Math.min(
    1,
    MAX_PHOTO_PX / Math.max(bitmap.width, bitmap.height),
  );
  const canvas = document.createElement("canvas");
  canvas.width = Math.round(bitmap.width * scale);
  canvas.height = Math.round(bitmap.height * scale);
  canvas.getContext("2d").drawImage(bitmap, 0, 0, canvas.width, canvas.height);
  const blob = await new Promise((resolve) =>
    canvas.toBlob(resolve, "image/jpeg", 0.8),
  );
  if (!blob) throw new Error("The photo could not be converted.");
  return { blob, portrait: bitmap.height > bitmap.width };
}

function slugOf(text) {
  return (
    text
      .toLowerCase()
      .normalize("NFKD")
      .replace(/[^a-z0-9]+/g, "-")
      .replace(/^-|-$/g, "") || "story"
  );
}

// A new story starts by asking for a pin. Leaving it empty gives an empty story.
CMS.registerDefaultValueProvider({
  collection: "stories",
  getValues: async () => {
    const pinUrl = window
      .prompt(
        "Pull this story from a pin?\n\nPaste the address of a public pin, or leave this empty to write the story by hand.",
      )
      ?.trim();
    if (!pinUrl) return undefined;
    try {
      const story = await fetchPinStory(pinUrl);
      return {
        title: story.title,
        when: story.when,
        paragraphs: story.paragraphs,
        pin: `${SITE}${story.link}`,
      };
    } catch (error) {
      window.alert(
        `${error.message}\n\nYou can still write the story by hand.`,
      );
      return undefined;
    }
  },
});

const rowStyle = {
  display: "grid",
  gridTemplateColumns: "6rem 1fr auto",
  gap: "0.75rem",
  alignItems: "start",
  padding: "0.75rem 0",
  borderTop: "1px solid rgb(128 128 128 / 0.3)",
};
const thumbStyle = {
  width: "6rem",
  height: "6rem",
  objectFit: "cover",
  borderRadius: "4px",
  background: "rgb(128 128 128 / 0.15)",
};
const fieldsStyle = { display: "grid", gap: "0.4rem" };
const inputStyle = { width: "100%", padding: "0.4rem 0.5rem", font: "inherit" };
const buttonsStyle = { display: "flex", gap: "0.5rem", flexWrap: "wrap" };
const buttonStyle = {
  padding: "0.4rem 0.75rem",
  font: "inherit",
  cursor: "pointer",
};

/** The photos of a story: prints with a caption, in the order they are shown. */
function StoryPhotos({
  value,
  onChange,
  entry,
  addFile,
  pickFile,
  getAsset,
  forID,
}) {
  const [busy, setBusy] = React.useState("");
  const [problem, setProblem] = React.useState("");
  const prints = Array.isArray(value) ? value : (value?.toJS?.() ?? []);
  const pin = entry?.getIn(["data", "pin"]);
  const title = entry?.getIn(["data", "title"]) ?? "";

  const change = (index, patch) =>
    onChange(
      prints.map((print, i) => (i === index ? { ...print, ...patch } : print)),
    );
  const move = (index, by) => {
    const next = [...prints];
    const [print] = next.splice(index, 1);
    next.splice(index + by, 0, print);
    onChange(next);
  };

  const addPhoto = async () => {
    setProblem("");
    const picked = await pickFile({ accept: "image/*" });
    const file = Array.isArray(picked) ? picked[0] : picked;
    if (file) {
      onChange([
        ...prints,
        { src: file.value, alt: "", caption: "", shape: "landscape" },
      ]);
    }
  };

  const copyFromPin = async () => {
    setProblem("");
    setBusy("Reading the pin…");
    try {
      const story = await fetchPinStory(pin);
      const added = [];
      let failed = 0;
      for (const [index, photo] of story.photos.entries()) {
        setBusy(`Copying photo ${index + 1} of ${story.photos.length}…`);
        try {
          const { blob, portrait } = await downloadPhoto(photo.url);
          const src = await addFile(blob, {
            name: `${slugOf(title || story.title)}-${prints.length + added.length + 1}.jpg`,
          });
          added.push({
            src,
            alt: "",
            caption: "",
            shape: portrait ? "portrait" : "landscape",
          });
        } catch {
          failed += 1;
        }
      }
      onChange([...prints, ...added]);
      if (story.photos.length === 0) setProblem("The pin has no photos.");
      else if (failed > 0) {
        setProblem(
          `${failed} of ${story.photos.length} photos could not be copied.`,
        );
      }
    } catch (error) {
      setProblem(error.message);
    }
    setBusy("");
  };

  const input = (index, key, placeholder) =>
    h("input", {
      style: inputStyle,
      placeholder,
      value: prints[index][key] ?? "",
      onChange: (event) => change(index, { [key]: event.target.value }),
    });
  const button = (label, onClick, disabled, title) =>
    h(
      "button",
      { type: "button", style: buttonStyle, onClick, disabled, title },
      label,
    );

  return h(
    "div",
    { id: forID },
    prints.map((print, index) =>
      h(
        "div",
        { key: index, style: rowStyle },
        h("img", {
          style: thumbStyle,
          src: getAsset?.(print.src)?.url ?? print.src,
          alt: "",
        }),
        h(
          "div",
          { style: fieldsStyle },
          input(index, "caption", "Handwritten caption"),
          input(index, "alt", "Description for screen readers"),
          h(
            "select",
            {
              style: inputStyle,
              value: print.shape ?? "landscape",
              onChange: (event) => change(index, { shape: event.target.value }),
            },
            h("option", { value: "landscape" }, "Landscape"),
            h("option", { value: "portrait" }, "Portrait"),
          ),
        ),
        h(
          "div",
          { style: { ...buttonsStyle, flexDirection: "column" } },
          button("Up", () => move(index, -1), index === 0),
          button("Down", () => move(index, 1), index === prints.length - 1),
          button("Remove", () =>
            onChange(prints.filter((_, i) => i !== index)),
          ),
        ),
      ),
    ),
    h(
      "div",
      { style: { ...buttonsStyle, paddingTop: "0.75rem" } },
      button("Add a photo", addPhoto, !!busy),
      button(
        "Copy photos from the pin",
        copyFromPin,
        !!busy || !pin,
        pin ? undefined : "Fill in the pin this story comes from first",
      ),
    ),
    busy ? h("p", { role: "status" }, busy) : null,
    problem ? h("p", { role: "alert" }, problem) : null,
  );
}

CMS.registerFieldType("story-photos", StoryPhotos);

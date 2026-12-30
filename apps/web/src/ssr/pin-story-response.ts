import { loadPinStory } from "@/ssr/pin-story";
import { createServerSupabase } from "@/ssr/server-supabase";

export type JsonAnswer = {
  status: number;
  headers: Record<string, string>;
  body: string;
};

function answer(status: number, body: unknown): JsonAnswer {
  return {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      // The content editor asks from another address; nothing here is private.
      "Access-Control-Allow-Origin": "*",
      "Cache-Control": "no-store",
    },
    body: JSON.stringify(body),
  };
}

/** Answers `GET /api/pin-story?url=…` with the text and photos of a public pin. */
export async function pinStoryResponse(
  url: string | null,
): Promise<JsonAnswer> {
  if (!url) return answer(400, { error: "Give the address of a pin as url." });
  try {
    const story = await loadPinStory(url, createServerSupabase());
    return story
      ? answer(200, story)
      : answer(404, { error: "No public pin was found at that address." });
  } catch (error) {
    console.error("pin-story failed", error);
    return answer(500, { error: "The pin could not be read." });
  }
}

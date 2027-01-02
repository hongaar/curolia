import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, waitFor } from "@testing-library/react";
import { expect, it, vi } from "vitest";

const partsLoaded = vi.hoisted(() => vi.fn());

vi.mock("@/components/pins/pin-detail-parts", () => {
  partsLoaded();
  return {};
});
vi.mock("@/components/pins/pin-detail-body", () => ({
  PinDetailBody: () => null,
}));
vi.mock("@/lib/use-pin-photos", () => ({
  usePinPhotosSignedUrls: () => ({ photos: [], signedUrlByPhotoId: {} }),
}));
vi.mock("@/lib/supabase", () => {
  const query = {
    select: () => query,
    eq: () => query,
    // The pin's own data never arrives in this test.
    maybeSingle: () => new Promise(() => {}),
  };
  return { supabase: { from: () => query } };
});

import { PinDetailSideSheet } from "./pin-detail-side-sheet";

it("loads the parts of the pin details without waiting for the pin", async () => {
  render(
    <QueryClientProvider client={new QueryClient()}>
      <PinDetailSideSheet
        pinId="pin"
        mapId="map"
        mapRoute={null}
        mapPins={[]}
        onNavigatePin={() => {}}
        onClose={() => {}}
      />
    </QueryClientProvider>,
  );
  await waitFor(() => expect(partsLoaded).toHaveBeenCalledOnce());
});

import type { Meta, StoryObj } from "@storybook/react";
import {
  CalendarIcon,
  CloudSunIcon,
  Link2Icon,
  MapPinIcon,
  PencilIcon,
  SunIcon,
  XIcon,
} from "lucide-react";
import { useState } from "react";
import { MemoryRouter } from "react-router-dom";

import { componentStoryMeta, storyDocs } from "../../storybook/docs";
import { BottomSheet } from "../bottom-sheet";
import { Button } from "../button";
import { MapSidePanel } from "../map";
import { AppPageLayout, PagePanel } from "../page";
import { PageBackButton } from "../page-back-button";
import { PinMetadataFooter } from "../pin-metadata-footer";
import { PinPhotoGallery } from "../pin-photo-gallery";
import { PinSequenceNavCompact } from "../pin-sequence-nav";
import { TagBadge } from "../tag-badge";
import { TripTimeline, type TripTimelineItem } from "../trip-timeline";
import {
  PinDetailActions,
  PinDetailBadge,
  PinDetailBadgeRow,
  PinDetailContent,
  PinDetailCover,
  PinDetailCoverPlace,
  PinDetailCoverTitle,
  PinDetailMeta,
  PinDetailText,
  PinDetailDescription,
  PinDetailHeader,
  PinDetailHeaderMain,
  PinDetailTitle,
  PinDetailTopActions,
  type PinDetailCoverSurface,
} from "./pin-detail";

type DemoPhoto = { id: string; url: string; width: number; height: number };
type DemoTag = { name: string; color: string; emoji?: string };

type DemoPin = {
  title: string;
  photos?: DemoPhoto[];
  /** The cover's address is still being signed. */
  coverLoading?: boolean;
  tags?: DemoTag[];
  days?: string;
  place?: string;
  weather?: { text: string; sunny?: boolean } | "loading";
  description?: string;
  stops?: TripTimelineItem[];
  currentStop?: string;
  canEdit?: boolean;
  footer?: string;
};

function photo(id: string, unsplash: string, width: number, height: number) {
  return {
    id,
    url: `https://images.unsplash.com/${unsplash}?w=${width}&h=${height}&q=70&auto=format&fit=crop`,
    width,
    height,
  };
}

const PHOTOS: DemoPhoto[] = [
  photo("a", "photo-1469854523086-cc02fe5d8800", 1200, 800),
  photo("b", "photo-1506905925346-21bda4d32df4", 900, 600),
  photo("c", "photo-1441974231531-c6227db76b6e", 700, 1000),
  photo("d", "photo-1472214103451-9374bd1c798e", 900, 600),
  photo("e", "photo-1469474968028-56623f02e42e", 1000, 600),
  photo("f", "photo-1516426122078-c23e76319801", 800, 800),
  photo("g", "photo-1488646953014-85cb44e25828", 900, 600),
];

const PORTRAIT = photo("p", "photo-1441974231531-c6227db76b6e", 800, 1200);

const BLUE = "#3b6fd9";
const GREEN = "#2e8b62";
const PURPLE = "#7b52c7";
const ORANGE = "#e0662a";

const TRIP: TripTimelineItem[] = [
  { id: "1", title: "Christchurch", color: GREEN, date: "2026-11-10" },
  { id: "2", title: "Hokitika Gorge", color: BLUE, date: "2026-11-12" },
  { id: "3", title: "Above the glacier", color: BLUE, date: "2026-11-15" },
  { id: "4", title: "Lake Hāwea", color: PURPLE, date: "2026-11-17" },
  { id: "5", title: "Lupins at Te Anau", color: ORANGE, date: "2026-11-19" },
  { id: "6", title: "Milford Sound", color: BLUE, date: "2026-11-21" },
];

function longTrip(count: number): TripTimelineItem[] {
  const colors = [BLUE, GREEN, PURPLE, ORANGE];
  return Array.from({ length: count }, (_, index) => {
    // Two or three stops a day, with a rest day now and then.
    const day = Math.floor(index / 2.5) + Math.floor(index / 14);
    const date = new Date(Date.UTC(2026, 5, 1 + day));
    return {
      id: String(index + 1),
      title: `Stop ${index + 1}`,
      color: colors[index % colors.length]!,
      date: date.toISOString().slice(0, 10),
    };
  });
}

const VIEWPOINT: DemoTag = { name: "Viewpoint", color: BLUE, emoji: "⛰️" };

const FULL_PIN: DemoPin = {
  title: "Hokitika Gorge",
  photos: PHOTOS,
  tags: [VIEWPOINT],
  days: "12 November 2026",
  place: "Kokatahi, New Zealand",
  weather: { text: "17°C" },
  description:
    "The water really is this blue. Go early, the swing bridge is yours until nine.\n\nWe parked the camper at the end of the gravel road and walked the loop twice, once before breakfast and once with coffee.",
  stops: TRIP,
  currentStop: "2",
  canEdit: true,
  footer: "Created Nov 12, 2026, 6:41 PM by Noor",
};

/**
 * How much of the pin's facts are badges:
 * - `badges`: tags, days, weather and place are all badges.
 * - `placeOnCover`: the place is on the photo, the days a quiet line above the text.
 * - `quiet`: as `placeOnCover`, and the weather joins the days; only tags are badges.
 * - `titleOnCover`: as `quiet`, with the title on the photo too.
 * - `cleanCover`: nothing written on the photo; tags and place are badges, and
 *   days and weather share the quiet line.
 * - `weatherBadge`: as `cleanCover`, with the weather a badge beside the place.
 * - `tagsOnCover`, `tagsBelowText`, `tagsBelowGallery`: place and weather are
 *   the badges, and the tags move to where the name says.
 */
type DemoVariant =
  | "badges"
  | "placeOnCover"
  | "quiet"
  | "titleOnCover"
  | "cleanCover"
  | "weatherBadge"
  | "tagsOnCover"
  | "tagsBelowText"
  | "tagsBelowGallery";

const VARIANTS: DemoVariant[] = [
  "badges",
  "placeOnCover",
  "quiet",
  "titleOnCover",
  "cleanCover",
  "weatherBadge",
  "tagsOnCover",
  "tagsBelowText",
  "tagsBelowGallery",
];

function PinDemoBody({
  pin,
  surface,
  variant,
  onStop,
}: {
  pin: DemoPin;
  surface: PinDetailCoverSurface;
  variant: DemoVariant;
  onStop?: (id: string) => void;
}) {
  const photos = pin.photos ?? [];
  const cover = photos[0];
  const hasCover = Boolean(cover) || pin.coverLoading;
  const onPage = surface === "page";
  const stops = pin.stops ?? [];
  const index = stops.findIndex((stop) => stop.id === pin.currentStop);
  const inTrip = stops.length > 1 && index >= 0;
  const endpoint = (stop: TripTimelineItem | undefined) =>
    stop ? { title: stop.title, onClick: () => onStop?.(stop.id) } : null;

  const actions = (
    <>
      {pin.canEdit ? (
        <Button variant="ghost" size="icon-sm" aria-label="Edit pin">
          <PencilIcon />
        </Button>
      ) : null}
      {surface === "sideSheet" ? (
        <Button variant="ghost" size="icon-sm" aria-label="Open the pin's page">
          <Link2Icon />
        </Button>
      ) : null}
      {onPage ? null : (
        <Button variant="ghost" size="icon-sm" aria-label="Close pin details">
          <XIcon />
        </Button>
      )}
    </>
  );
  const hasActions = pin.canEdit || !onPage;
  const allBadges = variant === "badges";
  const coverShown = Boolean(cover) && !pin.coverLoading;
  const tagsMoved =
    variant === "tagsOnCover" ||
    variant === "tagsBelowText" ||
    variant === "tagsBelowGallery";
  const weatherBadge = variant === "weatherBadge" || tagsMoved;
  const cleanCover = variant === "cleanCover" || weatherBadge;
  const placeBadge = allBadges || cleanCover;
  const placeOnCover = !placeBadge && coverShown && Boolean(pin.place);
  const titleOnCover = variant === "titleOnCover" && coverShown;
  const weatherInLine =
    variant === "quiet" ||
    variant === "titleOnCover" ||
    variant === "cleanCover";
  const weather =
    pin.weather && pin.weather !== "loading" ? (
      <>
        {pin.weather.sunny ? <SunIcon /> : <CloudSunIcon />} {pin.weather.text}
      </>
    ) : null;
  const metaParts = allBadges
    ? []
    : [
        pin.days,
        weatherInLine ? weather : null,
        placeOnCover || placeBadge ? null : pin.place,
      ].filter(Boolean);
  const showWeatherBadge = Boolean(pin.weather) && !weatherInLine;
  const tagBadges = pin.tags?.map((tag) => (
    <TagBadge
      key={tag.name}
      style={{ backgroundColor: tag.color, color: "white" }}
    >
      {tag.emoji ? `${tag.emoji} ` : ""}
      {tag.name}
    </TagBadge>
  ));
  const hasTags = (pin.tags?.length ?? 0) > 0;
  const tagsOnCover = variant === "tagsOnCover" && coverShown && hasTags;
  const tagsBelowText = variant === "tagsBelowText" && hasTags;
  const tagsBelowGallery = variant === "tagsBelowGallery" && hasTags;
  const tagsInRow =
    hasTags && !tagsOnCover && !tagsBelowText && !tagsBelowGallery;
  const badges =
    tagsInRow ||
    showWeatherBadge ||
    (allBadges && pin.days) ||
    (placeBadge && pin.place);
  const nav = inTrip ? (
    <PinSequenceNavCompact
      previous={endpoint(stops[index - 1])}
      next={endpoint(stops[index + 1])}
    />
  ) : null;
  const title = pin.title || "Untitled place";
  const place = placeOnCover ? (
    <PinDetailCoverPlace icon={<MapPinIcon />}>{pin.place}</PinDetailCoverPlace>
  ) : null;

  return (
    <>
      {hasCover ? (
        <PinDetailCover
          src={pin.coverLoading ? null : cover?.url}
          alt={pin.title}
          surface={surface}
          photoCount={cleanCover ? 1 : photos.length}
          actions={hasActions ? actions : null}
          caption={
            titleOnCover ? (
              <>
                <PinDetailCoverTitle>{title}</PinDetailCoverTitle>
                {place}
              </>
            ) : tagsOnCover ? (
              tagBadges
            ) : (
              place
            )
          }
          captionPlain={tagsOnCover}
          captionEnd={titleOnCover ? nav : null}
        />
      ) : null}
      {titleOnCover && !inTrip && !badges ? null : (
        <PinDetailHeader>
          {!hasCover && hasActions ? (
            <PinDetailTopActions>{actions}</PinDetailTopActions>
          ) : null}
          {titleOnCover ? null : (
            <PinDetailHeaderMain>
              <PinDetailTitle>{title}</PinDetailTitle>
              {nav ? <PinDetailActions>{nav}</PinDetailActions> : null}
            </PinDetailHeaderMain>
          )}
          {inTrip ? (
            <TripTimeline
              items={stops}
              currentId={pin.currentStop!}
              onSelect={(id) => onStop?.(id)}
            />
          ) : null}
          {badges ? (
            <PinDetailBadgeRow>
              {tagsInRow ? tagBadges : null}
              {allBadges && pin.days ? (
                <PinDetailBadge icon={<CalendarIcon />}>
                  {pin.days}
                </PinDetailBadge>
              ) : null}
              {placeBadge && pin.place ? (
                <PinDetailBadge icon={<MapPinIcon />}>
                  {pin.place}
                </PinDetailBadge>
              ) : null}
              {!showWeatherBadge ? null : pin.weather === "loading" ? (
                <PinDetailBadge loading />
              ) : pin.weather ? (
                <PinDetailBadge
                  icon={pin.weather.sunny ? <SunIcon /> : <CloudSunIcon />}
                >
                  {pin.weather.text}
                </PinDetailBadge>
              ) : null}
            </PinDetailBadgeRow>
          ) : null}
        </PinDetailHeader>
      )}
      <PinDetailContent>
        {metaParts.length > 0 || pin.description ? (
          <PinDetailText>
            {metaParts.length > 0 ? (
              <PinDetailMeta>
                {metaParts.map((part, at) => (
                  <span key={at}>
                    {at > 0 ? " · " : null}
                    {part}
                  </span>
                ))}
              </PinDetailMeta>
            ) : null}
            {pin.description ? (
              <PinDetailDescription
                markdown={pin.description}
                collapsible={!onPage}
              />
            ) : null}
          </PinDetailText>
        ) : null}
        {tagsBelowText ? (
          <PinDetailBadgeRow>{tagBadges}</PinDetailBadgeRow>
        ) : null}
        {photos.length > 1 ? (
          <PinPhotoGallery
            items={photos.slice(1)}
            layout="rows"
            balanceArea
            onOpen={() => {}}
          />
        ) : null}
        {tagsBelowGallery ? (
          <PinDetailBadgeRow>{tagBadges}</PinDetailBadgeRow>
        ) : null}
        {pin.footer ? <PinMetadataFooter createdLine={pin.footer} /> : null}
      </PinDetailContent>
    </>
  );
}

/** Keeps the open stop, so next, previous and the dots can be tried. */
function PinDemo({
  pin,
  surface,
  variant = "badges",
}: {
  pin: DemoPin;
  surface: PinDetailCoverSurface;
  variant?: DemoVariant;
}) {
  const [currentStop, setCurrentStop] = useState(pin.currentStop);
  const stop = pin.stops?.find((item) => item.id === currentStop);
  const moved = currentStop !== pin.currentStop && stop;
  return (
    <PinDemoBody
      pin={{
        ...pin,
        currentStop,
        title: moved ? stop.title : pin.title,
      }}
      surface={surface}
      variant={variant}
      onStop={setCurrentStop}
    />
  );
}

/** Stands in for the map behind a sheet. */
function MapBackdrop({ children }: { children?: React.ReactNode }) {
  return (
    <div
      data-story-map
      style={{
        position: "relative",
        height: "100vh",
        overflow: "hidden",
        background: "oklch(0.9 0.04 200)",
      }}
    >
      {children}
    </div>
  );
}

/** The side panel's box without its place on the map, to show many at once. */
function PanelCard({
  label,
  children,
}: {
  label: string;
  children: React.ReactNode;
}) {
  return (
    <figure style={{ margin: 0, width: "24rem" }}>
      <figcaption
        style={{
          marginBottom: "0.5rem",
          fontSize: "0.875rem",
          fontWeight: 600,
        }}
      >
        {label}
      </figcaption>
      <div
        style={{
          display: "flex",
          flexDirection: "column",
          gap: "var(--space-4)",
          overflow: "hidden",
          padding: "var(--space-6) 0",
          border: "1px solid var(--border)",
          borderRadius: "var(--radius-lg)",
          background: "var(--panel-bg-solid)",
        }}
      >
        {children}
      </div>
    </figure>
  );
}

const meta = {
  title: "Pin Detail Surfaces",
  ...componentStoryMeta(
    "A pin's details as the map and the pin page show them: cover photo, title with next and previous, the trip as a dotted line, and tags, days, weather and place as badges.",
    "Compose `PinDetailCover`, `PinDetailHeader` with `PinSequenceNavCompact` and `TripTimeline`, then `PinDetailBadgeRow`. Pass the cover the surface it sits in.",
  ),
  component: PinDetailCover,
  parameters: { layout: "fullscreen" },
  decorators: [
    (Story) => (
      <MemoryRouter>
        <Story />
      </MemoryRouter>
    ),
  ],
  args: { variant: "badges" },
  argTypes: { variant: { control: "select", options: VARIANTS } },
} satisfies Meta<{ variant: DemoVariant }>;

export default meta;
type Story = StoryObj<{ variant: DemoVariant }>;

export const SideSheet: Story = {
  parameters: storyDocs("Desktop: the panel at the right of the map."),
  render: ({ variant }) => (
    <MapBackdrop>
      <MapSidePanel>
        <PinDemo pin={FULL_PIN} surface="sideSheet" variant={variant} />
      </MapSidePanel>
    </MapBackdrop>
  ),
};

function SheetDemo({
  pin,
  full,
  variant,
}: {
  pin: DemoPin;
  full: boolean;
  variant: DemoVariant;
}) {
  return (
    <MapBackdrop>
      <BottomSheet
        open
        onOpenChange={() => {}}
        title={pin.title}
        overlay="none"
        syncHistoryBack={false}
        snapPoints={
          full ? [{ fraction: 1 }] : [{ fraction: 0.5 }, { fraction: 1 }]
        }
      >
        <div
          style={{
            display: "flex",
            flexDirection: "column",
            gap: "var(--space-4)",
            paddingBottom: "var(--space-6)",
          }}
        >
          <PinDemo pin={pin} surface="bottomSheet" variant={variant} />
        </div>
      </BottomSheet>
    </MapBackdrop>
  );
}

export const BottomSheetHalf: Story = {
  parameters: storyDocs(
    "Phone: the sheet as it opens, at half the screen. The handle lies over the cover.",
  ),
  render: ({ variant }) => (
    <SheetDemo pin={FULL_PIN} full={false} variant={variant} />
  ),
};

export const BottomSheetFull: Story = {
  parameters: storyDocs("Phone: the sheet dragged to the full screen."),
  render: ({ variant }) => <SheetDemo pin={FULL_PIN} full variant={variant} />,
};

export const BottomSheetWithoutPhoto: Story = {
  parameters: storyDocs(
    "Phone: a pin without photos keeps the handle above the title.",
  ),
  render: ({ variant }) => (
    <SheetDemo
      pin={{ ...FULL_PIN, photos: [] }}
      full={false}
      variant={variant}
    />
  ),
};

export const FullPage: Story = {
  parameters: storyDocs("The pin's own page, on a wide screen and on a phone."),
  render: ({ variant }) => (
    <AppPageLayout
      width="2xl"
      toolbar={<PageBackButton label="Back to South Island by camper" />}
    >
      <PagePanel>
        <PinDemo pin={FULL_PIN} surface="page" variant={variant} />
      </PagePanel>
    </AppPageLayout>
  ),
};

const EDGE_CASES: { label: string; pin: DemoPin }[] = [
  { label: "Everything filled in", pin: FULL_PIN },
  {
    label: "No photos: buttons in a row above the title",
    pin: { ...FULL_PIN, photos: [] },
  },
  {
    label: "One photo: no count, no grid",
    pin: { ...FULL_PIN, photos: PHOTOS.slice(0, 1), description: undefined },
  },
  {
    label: "Upright cover photo is cropped to the same height",
    pin: { ...FULL_PIN, photos: [PORTRAIT, ...PHOTOS.slice(1, 3)] },
  },
  {
    label: "Long title, first stop of the trip",
    pin: {
      ...FULL_PIN,
      title: "The long way round to the Franz Josef glacier viewpoint car park",
      currentStop: "1",
      photos: PHOTOS.slice(3, 5),
    },
  },
  {
    label: "Last stop, viewer who may not edit",
    pin: {
      ...FULL_PIN,
      currentStop: "6",
      canEdit: false,
      photos: PHOTOS.slice(4),
    },
  },
  {
    label: "No date: not part of the trip",
    pin: {
      ...FULL_PIN,
      days: undefined,
      weather: undefined,
      stops: undefined,
      photos: PHOTOS.slice(5),
    },
  },
  {
    label: "Many tags, several days, long place name",
    pin: {
      ...FULL_PIN,
      photos: [],
      tags: [
        VIEWPOINT,
        { name: "Hike", color: GREEN, emoji: "🥾" },
        { name: "Swim", color: "#1f9bb5", emoji: "🏊" },
        { name: "Camp", color: ORANGE, emoji: "⛺" },
        { name: "Kid friendly", color: PURPLE },
        { name: "Free", color: "#6b7280" },
      ],
      days: "12 – 14 November 2026",
      place:
        "Hokitika Gorge Scenic Reserve, Kokatahi, Westland District, West Coast, New Zealand",
      weather: { text: "11 – 19°C", sunny: true },
    },
  },
  {
    label: "Weather and cover still loading",
    pin: { ...FULL_PIN, coverLoading: true, weather: "loading" },
  },
  {
    label: "Nothing but a place",
    pin: { title: "", canEdit: true },
  },
  {
    label: "Trip of 40 stops, near its end",
    pin: {
      ...FULL_PIN,
      photos: PHOTOS.slice(1, 2),
      stops: longTrip(40),
      currentStop: "36",
      description: undefined,
    },
  },
  {
    label: "Trip of 200 stops: the 25 around this one",
    pin: {
      ...FULL_PIN,
      photos: [],
      stops: longTrip(200),
      currentStop: "120",
      description: undefined,
    },
  },
];

export const EdgeCases: Story = {
  parameters: storyDocs(
    "Combinations of data in the side panel's width: no photos, one photo, upright cover, long title, ends of a trip, no date, many tags, loading and long trips.",
  ),
  render: ({ variant }) => (
    <div
      style={{
        display: "flex",
        flexWrap: "wrap",
        alignItems: "flex-start",
        gap: "1.5rem",
        padding: "1.5rem",
      }}
    >
      {EDGE_CASES.map(({ label, pin }) => (
        <PanelCard key={label} label={label}>
          <PinDemo pin={pin} surface="sideSheet" variant={variant} />
        </PanelCard>
      ))}
    </div>
  ),
};

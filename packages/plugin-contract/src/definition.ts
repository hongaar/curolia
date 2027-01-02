import type { SupabaseClient } from "@supabase/supabase-js";
import type { ComponentType } from "react";
import type { PluginAccountSettingsComponent } from "./account-panel";
import type { PluginContributions } from "./contributions";
import type { ExploreCategoryContribution } from "./explore";
import type { MapPluginLike } from "./map-config";

/** Props for optional pin editor UI next to native photo upload (cloud library importers). */
export type PinPhotoImportSlotProps = {
  supabase: SupabaseClient;
  /** Current signed-in user id (shell reads from auth); omit when logged out. */
  userId?: string | null;
  pinId: string;
  mapId: string;
  /** Pin dates (`YYYY-MM-DD`). In the pin editor these are the current form values, saved or not. */
  pinDate?: string | null;
  pinEndDate?: string | null;
};

/** Title/description fields a plugin may suggest in the pin editor. */
export type PinEditorFieldSuggestion = {
  title?: string;
  description?: string;
};

/**
 * Who pin-attached read output is for.
 * - `map`: stored on the pin; any map viewer may see it (subject to map display prefs).
 * - `viewer`: uses the current viewer's credentials or preferences (e.g. Last.fm scrobbles).
 */
export type PluginPinOutputScope = "map" | "viewer";

/** Shell context for pin-scoped plugin surfaces. */
export type PinSurface = "display" | "edit";

/** Shared pin-scoped props for plugin surfaces (photo slots, pin detail panels, …). */
export type PinContextProps = PinPhotoImportSlotProps & {
  /** Coordinates from the open pin form (edit flow); omit on read-only surfaces. */
  pinLat?: number | null;
  pinLng?: number | null;
  hasPinTitle?: boolean;
  hasPinDescription?: boolean;
  onApplyPinSuggestion?: (fields: PinEditorFieldSuggestion) => void;
  /**
   * `display` on read-only pin detail; `edit` in the pin editor. Map-scoped
   * {@link PinDetailSection} components must not require `user_plugins` when `display`.
   */
  pinSurface?: PinSurface;
};

/**
 * Props for a plugin background-suggestion surface rendered on the pin detail
 * page. Plugins fetch enrichment info in the background (cached via the shell's
 * query client) and may render {@link import("@curolia/ui/suggestion-card")}
 * cards proposing an action (e.g. attaching a nearby place or article).
 *
 * The shell only mounts this slot when the current user can edit the map, so a
 * plugin can assume edit access. `canEdit` is still passed for completeness.
 */
export type PinSuggestionSlotProps = {
  supabase: SupabaseClient;
  /** Current signed-in user id; omit when logged out. */
  userId?: string | null;
  pinId: string;
  mapId: string;
  /** Pin coordinates (used for distance + cache keys). */
  pinLat?: number | null;
  pinLng?: number | null;
  /** Always true when mounted (shell gates on edit access). */
  canEdit: boolean;
};

/** Props for plugin enrichment while drafting a new pin (before `pinId` exists). */
export type PinDraftEnrichmentSlotProps = {
  supabase: SupabaseClient;
  userId?: string | null;
  mapId: string;
  lat: number;
  lng: number;
  hasTitle: boolean;
  hasDescription: boolean;
  onApplySuggestion: (fields: PinEditorFieldSuggestion) => void;
};

/** Props for plugin actions rendered on pin detail and map marker popovers. */
export type PinDetailActionProps = PinContextProps & {
  pinLat: number;
  pinLng: number;
  pinTitle?: string | null;
  /** `header` = pin detail actions row; `popover` = map marker popover footer. */
  surface: "header" | "popover";
};

/**
 * Props for read-only pin interaction surfaces (comments, reactions, …).
 * Mounted for all viewers when the plugin is active on the map.
 */
export type PinInteractionSectionProps = PinContextProps & {
  /** Opens the host's dialog to report a comment of someone else. */
  onReportComment?: (comment: {
    id: string;
    /** Null for a visitor without an account. */
    authorUserId: string | null;
    authorName: string;
  }) => void;
};

/** Props for compact pin metadata rows on blog entries and list cards. */
export type PinMetaSummaryProps = PinContextProps;

/**
 * Props for pin interaction composers (comment form, reaction picker, …).
 * Gated on map role / interaction policy, not on account `user_plugins`.
 */
export type PinInteractionComposerProps = PinContextProps;

/** Props for per-map plugin settings panels rendered in the map settings dialog. */
export type MapSettingsPanelProps = {
  supabase: SupabaseClient;
  /** Resolved Supabase project base URL (platform-aware). Used by plugins that construct public URLs. */
  supabaseUrl?: string;
  mapId: string;
  /** Per-map plugin row; undefined when none saved yet. */
  jp: MapPluginLike | undefined;
  /** Whether the plugin is enabled for the current account. */
  pluginGloballyEnabled: boolean;
  readOnly?: boolean;
};

export type PluginIconComponent = ComponentType<{
  className?: string;
  size?: 4 | 5 | 6;
}>;

export type PluginDefinition = {
  id: string;
  displayName: string;
  description?: string;
  /** UI icon component provided by plugin package. */
  icon: PluginIconComponent;
  /** When false, UI shows that sync is not implemented yet */
  implemented: boolean;
  /**
   * When true, the plugins catalog hides this plugin until the user opts in
   * to experimental plugins. Still fully usable once enabled.
   */
  experimental?: boolean;
  /** Optional metadata for settings UI, hooks registry, and Edge deploy lists */
  contributions?: PluginContributions;
  /**
   * Account-wide configuration rendered below the title/description + enabled toggle
   * (OAuth linking, API keys, etc.).
   */
  AccountSettingsPanel?: PluginAccountSettingsComponent;
  /**
   * Rendered inline next to “Upload photos” in the pin editor when the plugin can import
   * library media for an existing pin.
   */
  PinPhotoImportSlot?: ComponentType<PinPhotoImportSlotProps>;
  /**
   * Optional body for the pin editor plugin card (existing pins). The web shell
   * wraps this in a card with the plugin icon and display name.
   */
  PinFormSection?: ComponentType<PinContextProps>;
  /**
   * Optional read-only block on the pin detail page.
   */
  PinDetailSection?: ComponentType<PinContextProps>;
  /**
   * Optional action control in the pin detail header and map marker popover
   * (e.g. open external navigation).
   */
  PinDetailAction?: ComponentType<PinDetailActionProps>;
  /**
   * Optional background-suggestion surface on the pin detail page. Rendered only
   * for users with edit access; the plugin fetches info in the background
   * (cached) and proposes an action via suggestion cards (e.g. attach a nearby
   * place / article). Returns null when there is nothing to suggest.
   */
  PinSuggestionSlot?: ComponentType<PinSuggestionSlotProps>;
  /**
   * Optional enrichment while creating a new pin (no `pinId` yet). Rendered when
   * draft coordinates are valid.
   */
  PinDraftEnrichmentSlot?: ComponentType<PinDraftEnrichmentSlotProps>;
  /**
   * Optional per-map settings panel rendered inside the map settings dialog.
   * Replaces the hard-coded switch in the app shell.
   */
  MapSettingsPanel?: ComponentType<MapSettingsPanelProps>;
  /**
   * Read-only interaction block on the pin detail page (comments list, reaction
   * counts, …). Map-scoped; mounted for all viewers when the plugin is active.
   */
  PinInteractionSection?: ComponentType<PinInteractionSectionProps>;
  /**
   * Compact read-only metadata for blog pin entries and list rows (comment
   * counts, reaction tallies, enrichment hints, …). Returns null when there is
   * nothing to show.
   */
  PinMetaSummary?: ComponentType<PinMetaSummaryProps>;
  /**
   * Composer for pin interactions (comment form, reaction picker). Shown when the
   * viewer may interact per map policy; not gated on account plugin enablement.
   * Prefer a single {@link PinInteractionSection} when list and composer share one
   * surface.
   */
  PinInteractionComposer?: ComponentType<PinInteractionComposerProps>;
  /**
   * Map-scoped explore categories (places, routes, …). A plugin may contribute
   * multiple categories with filters, fetch logic, and map rendering metadata.
   */
  exploreCategories?: readonly ExploreCategoryContribution[];
  /**
   * Sort order on pin detail (lower first). Reactions typically precede comments.
   */
  pinInteractionOrder?: number;
  /**
   * Sort order for {@link PinMetaSummary} rows (lower first). Falls back to
   * {@link pinInteractionOrder} when unset.
   */
  pinMetaSummaryOrder?: number;
  /**
   * When true, {@link PinInteractionSection} renders without plugin card chrome.
   */
  pinInteractionPlain?: boolean;
  /**
   * When true, {@link PinDetailSection} is rendered without the default plugin
   * card chrome (icon, title, bordered card). Use for embed-first surfaces.
   */
  pinDetailPlain?: boolean;
  /**
   * Who may see pin-attached read output. Default `map` when {@link PinDetailSection}
   * is set. `viewer` keeps output behind the viewer's account plugin toggle.
   */
  pinOutputScope?: PluginPinOutputScope;
};

export type PluginRegistry = Record<string, PluginDefinition>;

export type PluginPackageManifest = PluginDefinition;

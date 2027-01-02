import { usePageTitle } from "@/hooks/use-page-title";
import { formatPageTitle } from "@/lib/page-title";
import { PageBackButton } from "@/components/layout/page-back-button";
import { MapPluginsSection } from "@/components/map-collection/map-plugins-section";
import { MapSharingSection } from "@/components/map-collection/map-sharing-section";
import { MapViewsSettingsField } from "@/components/map-collection/map-views-settings-field";
import { useUnsavedEdits } from "@/components/unsaved-edits/use-unsaved-edits";
import { MapCoverPinPhotoPicker } from "@/components/map/map-cover-pin-photo-picker";
import { useActivePageSection } from "@/hooks/use-active-page-section";
import { useMapSlugRouteSync } from "@/hooks/use-map-slug-route-sync";
import { useMinMd } from "@/hooks/use-min-md";
import type { MapWithOwnerSlug } from "@/lib/app-paths";
import {
  mapSettingsHref,
  mapViewHref,
  resolveMapFromSettingsParam,
} from "@/lib/app-paths";
import { removeMapCover, setMapCoverFromFile } from "@/lib/map-cover";
import {
  defaultMapIcon,
  normalizeMapIconForPersist,
} from "@/lib/map-display-icon";
import { normalizeShowPinRoute } from "@/lib/map-pin-route";
import { mapRouteForMap } from "@/lib/map-route";
import { MAP_SETTINGS_SECTION } from "@/lib/map-settings-sections";
import {
  MAP_STYLE_PRESET_LABELS,
  normalizeMapStyleOptions,
  normalizeMapStylePreset,
  type MapStyleOptions,
  type MapStylePreset,
} from "@/lib/map-style";
import { MAP_STYLE_PREVIEW_SRC } from "@/lib/map-style-previews";
import {
  enabledMapViewsForSave,
  mapViewSettingsDirty,
  normalizeMapViewSettings,
  type MapViewSettings,
} from "@/lib/map-view-settings";
import { resolveMapByOwnerSlug } from "@/lib/resolve-map-slug";
import { resolveProfileBySlug } from "@/lib/resolve-profile-slug";
import { supabase } from "@/lib/supabase";
import { useEnabledPlugins } from "@/lib/use-enabled-plugins";
import { useAuth } from "@/providers/auth-provider";
import { useMap } from "@/providers/map-context";
import type { CuroliaMap } from "@/types/database";
import { Button } from "@curolia/ui/button";
import { Checkbox } from "@curolia/ui/checkbox";
import { ChoiceCard, ChoiceCards } from "@curolia/ui/choice-cards";
import { EntityLabelInput } from "@curolia/ui/entity-label-input";
import {
  Field,
  FieldControl,
  FieldDescription,
  FieldLabel,
  SrOnlyInput,
} from "@curolia/ui/form-layout";
import { Label } from "@curolia/ui/label";
import { MapCoverPreview } from "@curolia/ui/map-card";
import {
  AppPageLayout,
  PageAnchoredSection,
  PageAvatarActions,
  PageCenteredLoading,
  PageErrorText,
  PageFormBlockSpaced,
  PageHeader,
  PageHeaderLead,
  PageHeaderTitle,
  PageInlineActions,
  PageMuted,
  PagePanel,
  PageSideNav,
  PageSideNavGroup,
  PageSideNavGroupTitle,
  PageSideNavItem,
  PageSideNavLayout,
  PageSideNavLink,
  PageSideNavList,
} from "@curolia/ui/page";
import { Textarea } from "@curolia/ui/textarea";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { toast } from "sonner";

const MAX_MAP_DESCRIPTION_LENGTH = 500;

export function MapSettingsPage() {
  const { profileSlug: profileSlugParam, mapSlug: mapSlugParam } = useParams<{
    profileSlug: string;
    mapSlug: string;
  }>();
  const { user } = useAuth();
  const {
    maps,
    memberMaps,
    activeMapId,
    setActiveMapId,
    refetch: refetchMaps,
  } = useMap();
  const navigate = useNavigate();
  const qc = useQueryClient();
  /** The map whose settings the form was filled with. */
  const [formMapId, setFormMapId] = useState<string | null>(null);
  const [name, setName] = useState("");
  const [iconEmoji, setIconEmoji] = useState("");
  const [mapStyle, setMapStyle] = useState<MapStylePreset>("auto");
  const [styleOptions, setStyleOptions] = useState<MapStyleOptions>({
    hillshades: false,
    satelliteLabels: false,
  });
  const [showPinRoute, setShowPinRoute] = useState(false);
  const [mapViewSettings, setMapViewSettings] = useState<MapViewSettings>(
    normalizeMapViewSettings(null),
  );
  const [description, setDescription] = useState("");
  const [coverUrl, setCoverUrl] = useState("");
  const [coverPhotoId, setCoverPhotoId] = useState<string | null>(null);
  const [coverUploading, setCoverUploading] = useState(false);
  const coverInputRef = useRef<HTMLInputElement>(null);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useMapSlugRouteSync(profileSlugParam, mapSlugParam);

  const mapFromList = useMemo(
    () => resolveMapFromSettingsParam(maps, profileSlugParam, mapSlugParam),
    [maps, profileSlugParam, mapSlugParam],
  );

  const redirectMapQuery = useQuery({
    queryKey: [
      "settings_map_slug",
      profileSlugParam,
      mapSlugParam,
      maps.map((m) => m.id).join(","),
    ],
    queryFn: async () => {
      if (!profileSlugParam?.trim() || !mapSlugParam?.trim()) return null;
      const profile = await resolveProfileBySlug(profileSlugParam);
      if (!profile) return null;
      const resolved = await resolveMapByOwnerSlug(
        profile.profileId,
        mapSlugParam,
      );
      if (!resolved) return null;
      return maps.find((m) => m.id === resolved.mapId) ?? null;
    },
    enabled: Boolean(profileSlugParam && mapSlugParam && !mapFromList),
  });

  const map = mapFromList ?? redirectMapQuery.data ?? null;
  usePageTitle(map ? formatPageTitle("Map settings", map.name) : null);
  const mapId = map?.id ?? null;
  const isMember = Boolean(
    mapId && memberMaps.some((memberMap) => memberMap.id === mapId),
  );

  useEffect(() => {
    if (!map || isMember) return;
    navigate(mapViewHref("map", mapRouteForMap(map)), { replace: true });
  }, [map, isMember, navigate]);

  useEffect(() => {
    if (!map || !mapSlugParam || !profileSlugParam) return;
    const route = mapRouteForMap(map);
    if (
      route.profileSlug === profileSlugParam.trim() &&
      route.mapSlug === mapSlugParam.trim()
    ) {
      return;
    }
    navigate(mapSettingsHref(route), { replace: true });
  }, [map, mapSlugParam, profileSlugParam, navigate]);

  const roleQuery = useQuery({
    queryKey: ["map_member_role", mapId, user?.id],
    queryFn: async () => {
      if (!mapId || !user) return null;
      const { data, error: err } = await supabase
        .from("map_members")
        .select("role")
        .eq("map_id", mapId)
        .eq("user_id", user.id)
        .maybeSingle();
      if (err) throw err;
      return data?.role ?? null;
    },
    enabled: Boolean(mapId && user),
  });

  const isOwner = roleQuery.data === "owner";
  const isWideEnough = useMinMd();
  const { plugins: enabledPlugins } = useEnabledPlugins({
    queryEnabled: isOwner,
  });

  const coreNavItems = useMemo(
    () => [
      { id: MAP_SETTINGS_SECTION.general, label: "General" },
      { id: MAP_SETTINGS_SECTION.sharing, label: "Sharing" },
    ],
    [],
  );

  const pluginNavItems = useMemo(() => {
    if (!isOwner) return [];
    const items: { id: string; label: string }[] = [];
    for (const plugin of enabledPlugins) {
      if (!plugin.MapSettingsPanel) continue;
      items.push({
        id: MAP_SETTINGS_SECTION.plugin(plugin.id),
        label: plugin.contributions?.mapSettings?.title ?? plugin.displayName,
      });
    }
    return items;
  }, [enabledPlugins, isOwner]);

  const sectionNavItems = useMemo(
    () => [...coreNavItems, ...pluginNavItems],
    [coreNavItems, pluginNavItems],
  );

  const showSideNav = isWideEnough && sectionNavItems.length > 1;
  const sectionIds = useMemo(
    () => sectionNavItems.map((item) => item.id),
    [sectionNavItems],
  );
  const { active: activeSection, setActiveSection } = useActivePageSection(
    sectionIds,
    showSideNav,
  );

  const scrollToSection = useCallback(
    (id: string) => {
      setActiveSection(id);
      document.getElementById(id)?.scrollIntoView({
        behavior: "smooth",
        block: "start",
      });
    },
    [setActiveSection],
  );

  useEffect(() => {
    if (!map) return;
    // The cover is saved apart from the form.
    // eslint-disable-next-line react-hooks/set-state-in-effect -- follow the stored cover
    setCoverUrl(map.cover_url ?? "");
    setCoverPhotoId(map.cover_photo_id ?? null);
    // A map that was read again must not undo what the person typed.
    if (formMapId === map.id) return;
    setFormMapId(map.id);
    setName(map.name);
    setIconEmoji(map.icon_emoji ?? defaultMapIcon());
    setMapStyle(normalizeMapStylePreset(map.style));
    setStyleOptions(normalizeMapStyleOptions(map));
    setShowPinRoute(normalizeShowPinRoute(map.show_pin_route));
    setMapViewSettings(normalizeMapViewSettings(map));
    setDescription(map.description ?? "");
  }, [map, formMapId]);

  function isMapFormDirty(saved: CuroliaMap): boolean {
    const savedStyleOptions = normalizeMapStyleOptions(saved);
    return (
      name.trim() !== saved.name ||
      normalizeMapIconForPersist(iconEmoji) !== (saved.icon_emoji ?? null) ||
      mapStyle !== normalizeMapStylePreset(saved.style) ||
      styleOptions.hillshades !== savedStyleOptions.hillshades ||
      styleOptions.satelliteLabels !== savedStyleOptions.satelliteLabels ||
      showPinRoute !== normalizeShowPinRoute(saved.show_pin_route) ||
      mapViewSettingsDirty(saved, mapViewSettings) ||
      description.trim() !== (saved.description ?? "").trim()
    );
  }

  const dirty = Boolean(
    map && map.id === formMapId && isOwner && isMapFormDirty(map),
  );
  const unsaved = useUnsavedEdits(dirty);

  async function uploadCover(file: File) {
    if (!mapId || !isOwner) return;
    setCoverUploading(true);
    try {
      const publicUrl = await setMapCoverFromFile(mapId, file);
      setCoverUrl(publicUrl);
      setCoverPhotoId(null);
      toast.success("Cover photo updated");
      if (user) {
        await qc.invalidateQueries({ queryKey: ["maps", user.id] });
      }
      if (coverInputRef.current) coverInputRef.current.value = "";
    } catch (e) {
      toast.error(e instanceof Error ? e.message : "Could not upload cover.");
    } finally {
      setCoverUploading(false);
    }
  }

  async function removeCover() {
    if (!mapId || !isOwner) return;
    setCoverUploading(true);
    try {
      await removeMapCover(mapId);
      setCoverUrl("");
      setCoverPhotoId(null);
      toast.success("Cover photo removed");
      if (user) {
        await qc.invalidateQueries({ queryKey: ["maps", user.id] });
      }
    } catch (e) {
      toast.error(e instanceof Error ? e.message : "Could not remove cover.");
    } finally {
      setCoverUploading(false);
    }
  }

  async function save() {
    if (!mapId || !map || !name.trim()) return;
    setSaving(true);
    setError(null);
    const trimmedName = name.trim();
    const nameChanged = trimmedName !== map.name;
    const { error: err } = await supabase
      .from("maps")
      .update({
        name: trimmedName,
        icon_emoji: normalizeMapIconForPersist(iconEmoji),
        style: mapStyle,
        style_hillshades: styleOptions.hillshades,
        style_satellite_labels: styleOptions.satelliteLabels,
        show_pin_route: showPinRoute,
        default_map_view: mapViewSettings.defaultView,
        enabled_map_views: enabledMapViewsForSave(mapViewSettings.enabled),
        description: description.trim() || null,
        updated_at: new Date().toISOString(),
      })
      .eq("id", mapId);
    setSaving(false);
    if (err) {
      setError(err.message);
      toast.error(err.message);
      return;
    }
    toast.success("Map settings saved");
    if (user) {
      await qc.invalidateQueries({ queryKey: ["maps", user.id] });
      if (nameChanged) {
        await refetchMaps();
        const updatedMaps = qc.getQueryData<MapWithOwnerSlug[]>([
          "maps",
          user.id,
        ]);
        const updated = updatedMaps?.find((m) => m.id === mapId);
        if (updated?.owner_profile_slug && updated.slug) {
          unsaved.release();
          navigate(mapSettingsHref(mapRouteForMap(updated)), { replace: true });
        }
      }
    }
  }

  if (!mapSlugParam || !profileSlugParam) {
    return <PageCenteredLoading>Missing map.</PageCenteredLoading>;
  }

  if (!map) {
    if (redirectMapQuery.isPending && !mapFromList) {
      return <PageCenteredLoading>Loading map…</PageCenteredLoading>;
    }
    return (
      <AppPageLayout toolbar={<PageBackButton />}>
        <PagePanel>
          <PageMuted>
            You do not have access to this map or it does not exist.
          </PageMuted>
          <PageInlineActions spaced="tight">
            <Button
              variant="outline"
              size="sm"
              render={
                <Link
                  to={
                    memberMaps[0]?.owner_profile_slug && memberMaps[0]?.slug
                      ? mapViewHref("map", mapRouteForMap(memberMaps[0]))
                      : "/"
                  }
                />
              }
            >
              Back to map
            </Button>
          </PageInlineActions>
        </PagePanel>
      </AppPageLayout>
    );
  }

  if (!isMember) {
    return <PageCenteredLoading>Loading map…</PageCenteredLoading>;
  }

  const controlsDisabled = !isOwner || roleQuery.isLoading;

  const canSave = Boolean(name.trim()) && dirty && !saving;

  const sideNav = showSideNav ? (
    <PageSideNav aria-label="Map settings sections">
      <PageSideNavList>
        {coreNavItems.map((item) => (
          <PageSideNavItem key={item.id}>
            <PageSideNavLink
              active={activeSection === item.id}
              onClick={() => scrollToSection(item.id)}
            >
              {item.label}
            </PageSideNavLink>
          </PageSideNavItem>
        ))}
      </PageSideNavList>
      {pluginNavItems.length > 0 ? (
        <PageSideNavGroup>
          <PageSideNavGroupTitle>Plugins</PageSideNavGroupTitle>
          <PageSideNavList>
            {pluginNavItems.map((item) => (
              <PageSideNavItem key={item.id}>
                <PageSideNavLink
                  active={activeSection === item.id}
                  onClick={() => scrollToSection(item.id)}
                >
                  {item.label}
                </PageSideNavLink>
              </PageSideNavItem>
            ))}
          </PageSideNavList>
        </PageSideNavGroup>
      ) : null}
    </PageSideNav>
  ) : undefined;

  return (
    <AppPageLayout
      toolbar={showSideNav ? undefined : <PageBackButton />}
      width={showSideNav ? "2xl" : "narrow"}
    >
      <PageSideNavLayout
        nav={sideNav}
        navHeader={showSideNav ? <PageBackButton /> : undefined}
      >
        <PageAnchoredSection id={MAP_SETTINGS_SECTION.general}>
          <PagePanel>
            <PageHeader>
              <PageHeaderTitle>Map settings</PageHeaderTitle>
              <PageHeaderLead>Manage your map settings.</PageHeaderLead>
            </PageHeader>

            <PageFormBlockSpaced>
              {!isOwner && !roleQuery.isLoading ? (
                <PageMuted>Only owners can change map settings.</PageMuted>
              ) : null}
              <Field>
                <EntityLabelInput
                  id="jn-name"
                  label="Map name"
                  name={name}
                  onNameChange={setName}
                  placeholder="Map name"
                  disabled={!isOwner || roleQuery.isLoading}
                  emoji={iconEmoji}
                  onEmojiChange={setIconEmoji}
                  emojiFallback={defaultMapIcon()}
                />
              </Field>
              <Field>
                <FieldLabel id="map-style-label">Map style</FieldLabel>
                <ChoiceCards<MapStylePreset>
                  name="map-style"
                  value={mapStyle}
                  onValueChange={setMapStyle}
                  disabled={controlsDisabled}
                  aria-labelledby="map-style-label"
                >
                  <ChoiceCard
                    value="street"
                    label={MAP_STYLE_PRESET_LABELS.street.label}
                    description={MAP_STYLE_PRESET_LABELS.street.description}
                    previewSrc={MAP_STYLE_PREVIEW_SRC.street}
                    footer={
                      <MapStyleOptionCheckbox
                        label="Terrain"
                        checked={styleOptions.hillshades}
                        disabled={controlsDisabled || mapStyle !== "street"}
                        onCheckedChange={(checked) =>
                          setStyleOptions((prev) => ({
                            ...prev,
                            hillshades: checked,
                          }))
                        }
                      />
                    }
                  />
                  <ChoiceCard
                    value="auto"
                    label={MAP_STYLE_PRESET_LABELS.auto.label}
                    description={MAP_STYLE_PRESET_LABELS.auto.description}
                    previewSrc={MAP_STYLE_PREVIEW_SRC.auto}
                  />
                  <ChoiceCard
                    value="satellite"
                    label={MAP_STYLE_PRESET_LABELS.satellite.label}
                    description={MAP_STYLE_PRESET_LABELS.satellite.description}
                    previewSrc={MAP_STYLE_PREVIEW_SRC.satellite}
                    footer={
                      <MapStyleOptionCheckbox
                        label="Labels"
                        checked={styleOptions.satelliteLabels}
                        disabled={controlsDisabled || mapStyle !== "satellite"}
                        onCheckedChange={(checked) =>
                          setStyleOptions((prev) => ({
                            ...prev,
                            satelliteLabels: checked,
                          }))
                        }
                      />
                    }
                  />
                </ChoiceCards>
              </Field>
              <Field>
                <FieldLabel htmlFor="map-description">Description</FieldLabel>
                <FieldControl>
                  <Textarea
                    id="map-description"
                    value={description}
                    onChange={(e) => setDescription(e.target.value)}
                    placeholder="A short intro to this map"
                    disabled={controlsDisabled}
                    maxLength={MAX_MAP_DESCRIPTION_LENGTH}
                    rows={3}
                  />
                </FieldControl>
                <FieldDescription>
                  Optional. Shown on blog and gallery views and on your profile.
                </FieldDescription>
              </Field>
              <Field>
                <FieldLabel>Cover photo</FieldLabel>
                <FieldControl>
                  <MapCoverPreview
                    coverUrl={coverUrl.trim() || null}
                    iconEmoji={iconEmoji || defaultMapIcon()}
                  />
                </FieldControl>
                <SrOnlyInput
                  ref={coverInputRef}
                  type="file"
                  accept="image/jpeg,image/png,image/gif,image/webp"
                  aria-label="Upload map cover photo"
                  disabled={coverUploading || controlsDisabled}
                  onChange={(e) => {
                    const file = e.target.files?.[0];
                    if (file) void uploadCover(file);
                  }}
                />
                <PageAvatarActions>
                  <PageInlineActions spaced="none">
                    <Button
                      type="button"
                      variant="outline"
                      disabled={coverUploading || controlsDisabled}
                      onClick={() => coverInputRef.current?.click()}
                    >
                      {coverUploading ? "Working…" : "Upload cover"}
                    </Button>
                    <MapCoverPinPhotoPicker
                      mapId={map.id}
                      coverPhotoId={coverPhotoId}
                      disabled={coverUploading || controlsDisabled}
                      onWorkingChange={setCoverUploading}
                      onCoverSet={({ url, photoId }) => {
                        setCoverUrl(url);
                        setCoverPhotoId(photoId);
                        toast.success("Cover photo updated");
                      }}
                      onError={(message) => toast.error(message)}
                    />
                    <Button
                      type="button"
                      variant="ghost"
                      disabled={
                        coverUploading || controlsDisabled || !coverUrl.trim()
                      }
                      onClick={() => void removeCover()}
                    >
                      Remove cover
                    </Button>
                  </PageInlineActions>
                </PageAvatarActions>
                <FieldDescription>
                  Optional. Shown on your public profile map card.
                </FieldDescription>
              </Field>
              <Field>
                <MapViewsSettingsField
                  value={mapViewSettings}
                  onChange={setMapViewSettings}
                  disabled={controlsDisabled}
                />
              </Field>
              <Field>
                <FieldLabel>Route lines</FieldLabel>
                <Label>
                  <Checkbox
                    checked={showPinRoute}
                    disabled={controlsDisabled}
                    onCheckedChange={(value) => setShowPinRoute(value === true)}
                  />
                  Connect dated pins in chronological order on the map
                </Label>
              </Field>
              {error ? <PageErrorText>{error}</PageErrorText> : null}
              <PageInlineActions>
                <Button disabled={!canSave} onClick={() => void save()}>
                  Save
                </Button>
                {activeMapId !== map.id ? (
                  <Button
                    variant="secondary"
                    type="button"
                    onClick={() => {
                      setActiveMapId(map.id);
                      navigate(
                        map.owner_profile_slug
                          ? mapViewHref("map", mapRouteForMap(map))
                          : "/",
                      );
                    }}
                  >
                    Switch to this map
                  </Button>
                ) : null}
              </PageInlineActions>
            </PageFormBlockSpaced>
          </PagePanel>
        </PageAnchoredSection>

        <PageAnchoredSection id={MAP_SETTINGS_SECTION.sharing}>
          <MapSharingSection
            mapId={map.id}
            mapName={map.name}
            ownerProfileSlug={mapRouteForMap(map).profileSlug}
            mapSlug={map.slug}
            visibility={map.visibility}
            showOnProfile={map.show_on_profile}
            isOwner={isOwner}
          />
        </PageAnchoredSection>

        <MapPluginsSection
          mapId={map.id}
          isOwner={isOwner}
          roleLoading={roleQuery.isLoading}
          sectionIdForPlugin={
            showSideNav ? MAP_SETTINGS_SECTION.plugin : undefined
          }
        />
      </PageSideNavLayout>
      {unsaved.prompt}
    </AppPageLayout>
  );
}

function MapStyleOptionCheckbox({
  label,
  checked,
  disabled,
  onCheckedChange,
}: {
  label: string;
  checked: boolean;
  disabled: boolean;
  onCheckedChange: (checked: boolean) => void;
}) {
  return (
    <Label>
      <Checkbox
        checked={checked}
        disabled={disabled}
        onCheckedChange={(value) => onCheckedChange(value === true)}
      />
      {label}
    </Label>
  );
}

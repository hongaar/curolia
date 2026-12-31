import { useMinMd } from "@/hooks/use-min-md";
import { mapViewSegmentFromPathname } from "@/lib/app-paths";
import { featureFlags } from "@/lib/feature-flags";
import { hasNativeScreens } from "@/lib/native-screen";
import { BlogPage } from "@/pages/blog-page";
import { GalleryPage } from "@/pages/gallery-page";
import { MapPage } from "@/pages/map-page";
import { NativeListPage } from "@/pages/native-list-page";
import { NativeMapPage } from "@/pages/native-map-page";
import { useLocation } from "react-router-dom";

/**
 * Stable shell for map / blog / gallery base routes.
 * Desktop always keeps MapPage mounted when switching views; mobile uses fullscreen pages.
 */
export function MapViewRoute() {
  const isWideEnough = useMinMd();
  const { pathname } = useLocation();
  const segment = mapViewSegmentFromPathname(pathname);

  if (isWideEnough) {
    return <MapPage />;
  }

  if (segment === "blog" || segment === "gallery") {
    if (featureFlags.nativeLists && hasNativeScreens()) {
      return <NativeListPage view={segment} />;
    }
    return segment === "blog" ? <BlogPage /> : <GalleryPage />;
  }
  if (featureFlags.nativeMap && hasNativeScreens()) return <NativeMapPage />;
  return <MapPage />;
}

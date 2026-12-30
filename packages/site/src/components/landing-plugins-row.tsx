import type { ReactNode } from "react";

import type { LandingPluginId } from "../content/landing-types";
import styles from "../styles/landing.module.css";
import {
  CommentsIcon,
  GoogleMapsIcon,
  GooglePhotosIcon,
  OpenMeteoIcon,
  PolarstepsIcon,
  ReactionsIcon,
  SpotifyIcon,
} from "./plugin-marketing-icons";

export const landingPlugins: Record<
  LandingPluginId,
  { name: string; icon: ReactNode }
> = {
  "google-maps": { name: "Google Maps", icon: <GoogleMapsIcon size={5} /> },
  polarsteps: { name: "Polarsteps", icon: <PolarstepsIcon size={5} /> },
  "google-photos": {
    name: "Google Photos",
    icon: <GooglePhotosIcon size={5} />,
  },
  weather: { name: "Weather", icon: <OpenMeteoIcon size={5} /> },
  spotify: { name: "Spotify", icon: <SpotifyIcon size={5} /> },
  comments: { name: "Comments", icon: <CommentsIcon size={5} /> },
  reactions: { name: "Reactions", icon: <ReactionsIcon size={5} /> },
};

/** A short line of plugin logos under a feature. */
export function LandingPluginsRow({
  label,
  ids,
}: {
  label: string;
  ids: readonly LandingPluginId[];
}) {
  return (
    <div className={styles.plugins}>
      <p className={styles.pluginsLabel}>{label}</p>
      <ul className={styles.pluginsList}>
        {ids.map((id) => (
          <li key={id} className={styles.plugin}>
            {landingPlugins[id]?.icon}
            {landingPlugins[id]?.name}
          </li>
        ))}
      </ul>
    </div>
  );
}

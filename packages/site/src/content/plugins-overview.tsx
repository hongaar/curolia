import { cn } from "../lib/utils";
import landingStyles from "../styles/landing.module.css";
import { landingPlugins, type LandingPlugin } from "./landing-plugins";

/** What a group of plugins does for a map, in the order the page shows them. */
const pluginGroups: {
  title: string;
  text: string;
  color: string;
  ids: string[];
}[] = [
  {
    title: "Bring in what you already have",
    text: "Start with the places you saved elsewhere.",
    color: "#2f6bd8",
    ids: ["google-maps", "polarsteps", "strava"],
  },
  {
    title: "Add photos",
    text: "From your own library or from the commons.",
    color: "#e0a93b",
    ids: ["google-photos", "commons"],
  },
  {
    title: "Add context to a pin",
    text: "What the place and the day were like.",
    color: "#2e8b62",
    ids: ["open-meteo", "wikidata", "poi", "spotify", "lastfm"],
  },
  {
    title: "Find your way",
    text: "Lines between the pins, and the way back.",
    color: "#e8731c",
    ids: ["route", "directions"],
  },
  {
    title: "Share and hear back",
    text: "For the people who follow along.",
    color: "#7c4ddb",
    ids: ["comments", "reactions", "ical", "api"],
  },
];

const OTHER_GROUP = {
  title: "More",
  text: "Other things a map can do.",
  color: "#4a5268",
};

function pluginBadge(plugin: LandingPlugin): string | null {
  if (plugin.status === "coming-soon") return "Soon";
  if (plugin.badge) return plugin.badge;
  return plugin.experimental ? "Experimental" : null;
}

/** The groups with their plugins; a plugin no group names lands in "More". */
export function groupPlugins(plugins: readonly LandingPlugin[]) {
  const byId = new Map(plugins.map((plugin) => [plugin.id, plugin]));
  const grouped = new Set(pluginGroups.flatMap((group) => group.ids));
  const rest = plugins.filter((plugin) => !grouped.has(plugin.id));
  return [
    ...pluginGroups.map((group) => ({
      ...group,
      plugins: group.ids.flatMap((id) => byId.get(id) ?? []),
    })),
    { ...OTHER_GROUP, plugins: rest },
  ].filter((group) => group.plugins.length > 0);
}

/** One card of plugins per thing they do. Needs `landing-plugins.css`. */
export function PluginGroups({
  plugins = landingPlugins,
  children,
}: {
  plugins?: readonly LandingPlugin[];
  /** Shown among the cards, after the third one. */
  children?: React.ReactNode;
}) {
  const groups = groupPlugins(plugins);
  return (
    <div className="lx-plugin-groups">
      {groups.map((group, index) => (
        <div key={group.title} style={{ display: "contents" }}>
          <section
            className={cn(landingStyles.card, "lx-plugin-group")}
            style={{ "--dot": group.color } as React.CSSProperties}
          >
            <h2>{group.title}</h2>
            <p>{group.text}</p>
            <ul className="lx-plugin-list">
              {group.plugins.map((plugin) => {
                const badge = pluginBadge(plugin);
                return (
                  <li key={plugin.id}>
                    <span>{plugin.icon()}</span>
                    <div>
                      <h3>
                        {plugin.name}
                        {badge ? (
                          <span className="lx-plugin-badge">{badge}</span>
                        ) : null}
                      </h3>
                      <p>{plugin.description}</p>
                    </div>
                  </li>
                );
              })}
            </ul>
          </section>
          {index === 2 ? children : null}
        </div>
      ))}
    </div>
  );
}

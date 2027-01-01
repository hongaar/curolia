import { markdownBlocks } from "../content/markdown-text";
import {
  mediaUrl,
  siteContent,
  storyAt,
  storyPaths,
} from "../content/site-content";
import {
  MarketingFooter,
  MarketingHeader,
  MarketingLayout,
} from "../shell/marketing-shell";
import { cn } from "../lib/utils";
import storyHref from "../styles/landing-story.css?url";
import landingStyles from "../styles/landing.module.css";
import { Print } from "./landing-sections";

/** A drawn pin page of the app, for the card that ends a story. */
const SHOT = mediaUrl("/media/landing/screen-pin.jpg");
const SHOT_DARK = mediaUrl("/media/landing/screen-pin-dark.jpg");

type Stop = { to: string; title: string; photo?: string };

function stop(path: string): Stop {
  const story = storyAt(path.slice("/stories/".length));
  return {
    to: path,
    title: story?.title ?? "",
    photo: story?.photo?.src || story?.prints?.[0]?.src,
  };
}

/** A story before or after this one, as a pin at an end of the route. */
function RouteStop({ stop, place }: { stop: Stop; place: "start" | "end" }) {
  return (
    <a
      className={`lx-story-stop lx-story-stop-${place}`}
      href={stop.to}
      tabIndex={-1}
    >
      {stop.photo ? <img src={stop.photo} alt="" loading="lazy" /> : null}
      <span>{stop.title}</span>
    </a>
  );
}

/** The story in `content/stories/<name>.json` on a page of its own, or null. */
export function StoryPage({
  name,
  logoSrc = "/icon.png",
}: {
  name: string;
  logoSrc?: string;
}) {
  const story = storyAt(name);
  if (!story) return null;

  const prints = Array.isArray(story.prints) ? story.prints : [];
  // Without a photo of its own, the first print is the large photo.
  const photo = story.photo?.src ? story.photo : prints[0];
  const sidePrints = story.photo?.src ? prints : prints.slice(1);
  const text = story.body?.trim() || (story.paragraphs ?? []).join("\n\n");
  const cta = siteContent.closing.cta;
  // The stories before and after this one, in the order of their addresses.
  const at = storyPaths.indexOf(`/stories/${name}`);
  const around =
    storyPaths.length > 1 && at >= 0
      ? {
          previous: stop(
            storyPaths[(at + storyPaths.length - 1) % storyPaths.length]!,
          ),
          next: stop(storyPaths[(at + 1) % storyPaths.length]!),
        }
      : null;

  return (
    <MarketingLayout>
      <link rel="stylesheet" href={storyHref} precedence="default" />
      <MarketingHeader logoSrc={logoSrc} />
      <main className="lx-story">
        {around ? (
          <div className="lx-story-route" aria-hidden="true">
            <svg viewBox="0 0 100 100" preserveAspectRatio="none">
              <path d="M30 0C30 12 85 14 82 30S12 46 16 62S80 80 64 100" />
            </svg>
            <RouteStop stop={around.previous} place="start" />
            <RouteStop stop={around.next} place="end" />
          </div>
        ) : null}
        <article>
          <header className="lx-story-head">
            <p className="lx-story-when">{story.when}</p>
            <h1>{story.title}</h1>
          </header>
          {photo ? (
            <figure className="lx-story-photo">
              <img src={photo.src} alt={photo.alt} decoding="async" />
            </figure>
          ) : null}
          <div className="lx-story-body">
            <div className="lx-story-text">
              {markdownBlocks(text).map((block, index) =>
                block.kind === "heading" ? (
                  <h2 key={index}>{block.text}</h2>
                ) : block.kind === "list" ? (
                  <ul key={index}>
                    {block.items.map((item) => (
                      <li key={item}>{item}</li>
                    ))}
                  </ul>
                ) : (
                  <p key={index}>{block.text}</p>
                ),
              )}
            </div>
            {sidePrints.length > 0 ? (
              <div className="lx-story-prints">
                {sidePrints.map((print, index) => (
                  <Print key={print.src} print={print} index={index} />
                ))}
              </div>
            ) : null}
          </div>
          <aside className={cn(landingStyles.card, "lx-story-pin")}>
            <div className="lx-story-shot">
              <img
                className={landingStyles.markLight}
                src={SHOT}
                alt=""
                loading="lazy"
                decoding="async"
              />
              <img
                className={landingStyles.markDark}
                src={SHOT_DARK}
                alt=""
                loading="lazy"
                decoding="async"
              />
            </div>
            <div className="lx-story-pin-text">
              {story.pin ? (
                <>
                  <h2>This story is a pin</h2>
                  <p>
                    It lives on a map with its photos and its dates. Yours can
                    too.
                  </p>
                  <a className={landingStyles.button} href={story.pin}>
                    Open it on the map
                  </a>
                </>
              ) : (
                <>
                  <h2>{cta.title}</h2>
                  <p>{cta.text}</p>
                  <a className={landingStyles.button} href={cta.action.to}>
                    {cta.action.label}
                  </a>
                </>
              )}
            </div>
          </aside>
          {around ? (
            <nav className="lx-story-around" aria-label="More stories">
              <a href={around.previous.to}>Previous: {around.previous.title}</a>
              <a href={around.next.to}>Next: {around.next.title}</a>
            </nav>
          ) : null}
        </article>
      </main>
      <MarketingFooter />
    </MarketingLayout>
  );
}

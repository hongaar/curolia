import { markdownBlocks } from "../content/markdown-text";
import { siteContent, storyAt } from "../content/site-content";
import {
  MarketingFooter,
  MarketingHeader,
  MarketingLayout,
} from "../shell/marketing-shell";
import { cn } from "../lib/utils";
import storyHref from "../styles/landing-story.css?url";
import landingStyles from "../styles/landing.module.css";
import { Print } from "./landing-sections";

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

  return (
    <MarketingLayout>
      <link rel="stylesheet" href={storyHref} precedence="default" />
      <MarketingHeader logoSrc={logoSrc} />
      <main className="lx-story">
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
          </aside>
        </article>
      </main>
      <MarketingFooter />
    </MarketingLayout>
  );
}

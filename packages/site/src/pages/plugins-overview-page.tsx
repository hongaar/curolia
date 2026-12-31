import { Link } from "react-router-dom";

import { PluginGroups } from "../content/plugins-overview";
import {
  MarketingFooter,
  MarketingHeader,
  MarketingLayout,
} from "../shell/marketing-shell";
import pluginsHref from "../styles/landing-plugins.css?url";

export function PluginsOverviewPageContent({
  logoSrc = "/icon.png",
}: {
  logoSrc?: string;
} = {}) {
  return (
    <MarketingLayout>
      <link rel="stylesheet" href={pluginsHref} precedence="default" />
      <MarketingHeader logoSrc={logoSrc} />
      <main className="lx-plugins">
        <div className="lx-plugins-intro">
          <h1>Plugins for the apps you already use.</h1>
          <p>
            Each plugin does one job: bring places in, add photos, add context,
            show the way or let people respond. Switch on the ones you want, per
            map.
          </p>
        </div>
        <PluginGroups>
          <div className="lx-plugin-own">
            <h2>Write your own</h2>
            <p>
              Plugins are open source like the rest of Curolia. If the app you
              use is missing, you can add it.
            </p>
            <Link to="/developers">Read the developer guide</Link>
          </div>
        </PluginGroups>
      </main>
      <MarketingFooter />
    </MarketingLayout>
  );
}

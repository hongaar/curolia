import type { Meta, StoryObj } from "@storybook/react";
import { Search } from "lucide-react";
import { useStoryArgs } from "../../storybook/args";
import { componentStoryMeta, storyDocs } from "../../storybook/docs";
import { Button } from "../button";
import { DropdownMenu } from "../dropdown-menu";
import { AccountMenuContent, AccountMenuTrigger } from "../floating-nav-bar";
import { Input } from "../input";
import {
  MapPickerContent,
  MapPickerSettingsButton,
  MapPickerTrigger,
} from "../map-picker";
import {
  NotificationsIconPopoverTrigger,
  NotificationsPopoverContent,
  NotificationsPopoverHeader,
} from "../notifications-popover";
import { Popover } from "../popover";
import {
  SearchIcon,
  SearchInput,
  SearchMobileTrigger,
  SearchToolbarAnchor,
  SearchToolbarField,
} from "../search";
import { UserAvatar } from "../user-avatar";
import {
  MainToolbar,
  MainToolbarBrand,
  MainToolbarBrandAnchor,
} from "./main-toolbar";

const meta = {
  title: "Main Toolbar",
  ...componentStoryMeta(
    "App-wide top bar: Curolia brand, map picker, search, and account menu.",
    "Use `MainToolbar` on every signed-in page. Pass `mapPicker`, `search`, and `accountMenu` slots.",
  ),
  component: MainToolbar,
  args: {
    logoSrc: "/logo.svg",
    brandLabel: "Curolia",
  },
} satisfies Meta;

export default meta;
type Story = StoryObj;

function DemoMapPicker() {
  return (
    <DropdownMenu>
      <MapPickerTrigger
        mapEmoji="🗺️"
        mapName="My map"
        aria-label="Select map"
      />
      <MapPickerContent>
        <Button variant="ghost" size="sm">
          Map list…
        </Button>
      </MapPickerContent>
    </DropdownMenu>
  );
}

function DemoSearch({ mobileOpen = false }: { mobileOpen?: boolean }) {
  return (
    <Popover modal={false}>
      {mobileOpen ? null : (
        <SearchMobileTrigger
          icon={<Search aria-hidden />}
          label="Search"
          onClick={() => undefined}
        />
      )}
      <SearchToolbarAnchor mobileOpen={mobileOpen}>
        <SearchToolbarField>
          <SearchIcon>
            <Search aria-hidden />
          </SearchIcon>
          <SearchInput placeholder="Search…" aria-label="Search" />
        </SearchToolbarField>
      </SearchToolbarAnchor>
    </Popover>
  );
}

function DemoAccountMenu({ unreadCount }: { unreadCount?: number }) {
  return (
    <DropdownMenu>
      <AccountMenuTrigger
        title="Account"
        aria-label="Account menu"
        unreadCount={unreadCount}
      >
        <UserAvatar
          email="demo@curolia.app"
          storedAvatarUrl={null}
          label="Demo"
          size="full"
        />
      </AccountMenuTrigger>
      <AccountMenuContent>
        <Button variant="ghost" size="sm">
          Profile
        </Button>
      </AccountMenuContent>
    </DropdownMenu>
  );
}

function DemoNotifications() {
  return (
    <Popover modal={false}>
      <NotificationsIconPopoverTrigger hasUnread aria-label="Notifications" />
      <NotificationsPopoverContent align="end">
        <NotificationsPopoverHeader title="Notifications" action={null} />
      </NotificationsPopoverContent>
    </Popover>
  );
}

export const Default: Story = {
  parameters: storyDocs(
    "Desktop-style bar with brand, map picker, search, and account.",
  ),
  render: (args) => (
    <div style={{ minHeight: "6rem" }}>
      <MainToolbar
        {...args}
        mapPicker={<DemoMapPicker />}
        search={<DemoSearch />}
        notifications={<DemoNotifications />}
        accountMenu={<DemoAccountMenu />}
      />
    </div>
  ),
};

export const MapPickerOnly: Story = {
  parameters: storyDocs("Brand + map picker without toolbar search."),
  render: (args) => (
    <MainToolbar
      {...args}
      mapPicker={<DemoMapPicker />}
      accountMenu={<DemoAccountMenu />}
    />
  ),
};

export const WithInputSearch: Story = {
  parameters: storyDocs("Plain input in the search slot for layout checks."),
  render: (args) => (
    <MainToolbar
      {...args}
      mapPicker={<DemoMapPicker />}
      search={<Input placeholder="Search pins…" aria-label="Search" />}
      accountMenu={<DemoAccountMenu />}
    />
  ),
};

export const MobileMapChrome: Story = {
  parameters: {
    ...storyDocs(
      "Small viewport: map picker (with label) and settings beside the brand, unread notifications counted on the account button, the search button at the bottom left and `mobileBottom` at the bottom center (both hidden from 40rem).",
    ),
    viewport: { defaultViewport: "mobile1" },
  },
  render: (args) => (
    <div style={{ minHeight: "12rem" }}>
      <MainToolbar
        {...args}
        mapPicker={
          <>
            <DemoMapPicker />
            <MapPickerSettingsButton aria-label="Map settings" />
          </>
        }
        search={<DemoSearch />}
        accountMenu={<DemoAccountMenu unreadCount={3} />}
        mobileBottom={
          <Button variant="secondary" rounded>
            Map · Blog · Gallery
          </Button>
        }
      />
    </div>
  ),
};

export const MobileSearchOpen: Story = {
  parameters: {
    ...storyDocs("Small viewport with search open: the field covers the bar."),
    viewport: { defaultViewport: "mobile1" },
  },
  render: (args) => (
    <div style={{ minHeight: "12rem" }}>
      <MainToolbar
        {...args}
        mapPicker={<DemoMapPicker />}
        search={<DemoSearch mobileOpen />}
        accountMenu={<DemoAccountMenu />}
      />
    </div>
  ),
};

export const MobileCollapsedOnScroll: Story = {
  parameters: {
    ...storyDocs(
      "Small viewport over scrolled content: only the brand stays, on a round button. Tap it to open the full bar (`scrollState` goes from `collapsed` to `open`).",
    ),
    viewport: { defaultViewport: "mobile1" },
  },
  args: { scrollState: "collapsed" },
  argTypes: {
    scrollState: {
      control: "inline-radio",
      options: ["top", "collapsed", "open"],
    },
  },
  render: function Render(args) {
    const [{ scrollState }, updateArgs] = useStoryArgs<{
      scrollState: "top" | "collapsed" | "open";
    }>();
    return (
      <div style={{ minHeight: "12rem" }}>
        <MainToolbar
          {...args}
          scrollState={scrollState}
          brand={
            <MainToolbarBrandAnchor>
              {(className) => (
                <a
                  href="#home"
                  className={className}
                  aria-label={
                    scrollState === "collapsed" ? "Show toolbar" : "Curolia"
                  }
                  onClick={(event) => {
                    event.preventDefault();
                    if (scrollState === "collapsed") {
                      updateArgs({ scrollState: "open" });
                    }
                  }}
                >
                  <MainToolbarBrand />
                </a>
              )}
            </MainToolbarBrandAnchor>
          }
          mapPicker={<DemoMapPicker />}
          accountMenu={<DemoAccountMenu />}
        />
      </div>
    );
  },
};

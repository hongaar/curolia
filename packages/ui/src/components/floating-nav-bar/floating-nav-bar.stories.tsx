import type { Meta, StoryObj } from "@storybook/react";
import { Bell } from "lucide-react";
import { componentStoryMeta, storyDocs } from "../../storybook/docs";
import { Button } from "../button";
import {
  DropdownMenu,
  DropdownMenuGroup,
  DropdownMenuItem,
} from "../dropdown-menu";
import { UserAvatar } from "../user-avatar";
import {
  AccountMenuContent,
  AccountMenuItemIcon,
  AccountMenuItemLabel,
  AccountMenuSignedInLabel,
  AccountMenuTrigger,
} from "./floating-nav-bar";

const meta = {
  title: "Account Menu",
  ...componentStoryMeta(
    "Account dropdown primitives used in the main toolbar.",
    "Wrap content in `DropdownMenu` with `AccountMenuTrigger` and `AccountMenuContent`.",
  ),
  component: AccountMenuTrigger,
} satisfies Meta<typeof AccountMenuTrigger>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {
  parameters: storyDocs("Avatar trigger with sample menu items."),
  render: () => (
    <DropdownMenu>
      <AccountMenuTrigger title="Account" aria-label="Account menu">
        <UserAvatar
          email="demo@curolia.app"
          storedAvatarUrl={null}
          label="Demo"
          size="full"
        />
      </AccountMenuTrigger>
      <AccountMenuContent>
        <AccountMenuSignedInLabel
          displayName="Demo User"
          email="demo@curolia.app"
        />
        <Button variant="ghost" size="sm">
          Profile
        </Button>
        <Button variant="ghost" size="sm">
          Sign out
        </Button>
      </AccountMenuContent>
    </DropdownMenu>
  ),
};

export const UnreadDotOnTrigger: Story = {
  parameters: storyDocs(
    "Unread dot on the avatar must not clip at the trigger edge.",
  ),
  render: () => (
    <DropdownMenu defaultOpen>
      <AccountMenuTrigger title="Account" aria-label="Account menu">
        <UserAvatar
          email="demo@curolia.app"
          storedAvatarUrl={null}
          label="Demo"
          size="full"
          showUnreadDot
        />
      </AccountMenuTrigger>
      <AccountMenuContent>
        <AccountMenuSignedInLabel email="demo@curolia.app" />
      </AccountMenuContent>
    </DropdownMenu>
  ),
};

export const UnreadNotifications: Story = {
  parameters: storyDocs(
    "The number of unread notifications on the corner of the button and in the menu's row; more than nine show as 9+.",
  ),
  args: { unreadCount: 3 },
  render: (args) => (
    <DropdownMenu defaultOpen>
      <AccountMenuTrigger
        {...args}
        title="Account"
        aria-label={`Account menu, ${args.unreadCount} unread notifications`}
      >
        <UserAvatar
          email="demo@curolia.app"
          storedAvatarUrl={null}
          label="Demo"
          size="full"
        />
      </AccountMenuTrigger>
      <AccountMenuContent>
        <DropdownMenuGroup>
          <AccountMenuSignedInLabel email="demo@curolia.app" />
          <DropdownMenuItem>
            <AccountMenuItemIcon>
              <Bell />
            </AccountMenuItemIcon>
            <AccountMenuItemLabel unreadCount={args.unreadCount}>
              Notifications
            </AccountMenuItemLabel>
          </DropdownMenuItem>
        </DropdownMenuGroup>
      </AccountMenuContent>
    </DropdownMenu>
  ),
};

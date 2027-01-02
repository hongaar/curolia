import { useOpenOwnProfile, useOwnProfile } from "@/hooks/use-own-profile";
import { UserAvatar } from "@/components/user-avatar";
import { useUnreadNotificationsCount } from "@/hooks/use-map-access";
import { useMaxSm } from "@/hooks/use-max-sm";
import { leaveUnsavedEdits } from "@/lib/unsaved-edits";
import { useAuth } from "@/providers/auth-provider";
import { useNavigationShell } from "@/providers/navigation-shell-provider";
import {
  DropdownMenu,
  DropdownMenuGroup,
  DropdownMenuItem,
  DropdownMenuSeparator,
} from "@curolia/ui/dropdown-menu";
import {
  AccountMenuContent,
  AccountMenuItemIcon,
  AccountMenuItemLabel,
  AccountMenuSignedInLabel,
  AccountMenuTrigger,
} from "@curolia/ui/floating-nav-bar";
import { Bell, Info, Plug, Settings2, Star, User } from "lucide-react";
import { useNavigate } from "react-router-dom";

export function AccountMenu() {
  const navigate = useNavigate();
  const { signOut, user } = useAuth();
  const { openAboutDialog } = useNavigationShell();

  const profileQuery = useOwnProfile();
  const openProfile = useOpenOwnProfile();

  const unreadQuery = useUnreadNotificationsCount(user?.id);
  const unread = unreadQuery.data ?? 0;
  // Phones have no bell beside this menu, so the number of unread ones is shown here.
  const isPhone = useMaxSm();
  const unreadCount = isPhone ? unread : 0;
  const unreadText =
    unreadCount === 1
      ? ", 1 unread notification"
      : unreadCount > 1
        ? `, ${unreadCount} unread notifications`
        : "";

  return (
    <>
      <DropdownMenu>
        <AccountMenuTrigger
          title="Account"
          aria-label={`Account menu${unreadText}`}
          unreadCount={unreadCount}
        >
          <UserAvatar
            storedAvatarUrl={profileQuery.data?.avatar_url}
            email={user?.email}
            gravatarFallback={profileQuery.isFetched}
            gravatarSize={128}
            label="Account"
            size="full"
          />
        </AccountMenuTrigger>
        <AccountMenuContent>
          <DropdownMenuGroup>
            <AccountMenuSignedInLabel
              displayName={profileQuery.data?.display_name}
              email={user?.email}
            />
            <DropdownMenuSeparator />
            <DropdownMenuItem onClick={() => void openProfile()}>
              <AccountMenuItemIcon>
                <User />
              </AccountMenuItemIcon>
              Profile
            </DropdownMenuItem>
            <DropdownMenuItem onClick={() => navigate("/notifications")}>
              <AccountMenuItemIcon>
                <Bell />
              </AccountMenuItemIcon>
              <AccountMenuItemLabel
                showUnreadDot={unread > 0 && unreadCount === 0}
                unreadCount={unreadCount}
              >
                Notifications
              </AccountMenuItemLabel>
            </DropdownMenuItem>
            <DropdownMenuItem onClick={() => navigate("/settings")}>
              <AccountMenuItemIcon>
                <Settings2 />
              </AccountMenuItemIcon>
              Settings
            </DropdownMenuItem>
            <DropdownMenuItem onClick={() => navigate("/plugins")}>
              <AccountMenuItemIcon>
                <Plug />
              </AccountMenuItemIcon>
              Plugins
            </DropdownMenuItem>
            {isPhone ? (
              <DropdownMenuItem onClick={() => navigate("/whats-new")}>
                <AccountMenuItemIcon>
                  <Star />
                </AccountMenuItemIcon>
                What's new
              </DropdownMenuItem>
            ) : null}
            <DropdownMenuItem onClick={() => openAboutDialog()}>
              <AccountMenuItemIcon>
                <Info />
              </AccountMenuItemIcon>
              About
            </DropdownMenuItem>
            <DropdownMenuSeparator />
            <DropdownMenuItem
              variant="destructive"
              onClick={() => leaveUnsavedEdits(() => void signOut())}
            >
              Sign out
            </DropdownMenuItem>
          </DropdownMenuGroup>
        </AccountMenuContent>
      </DropdownMenu>
    </>
  );
}

import { PinDetailBadge } from "@curolia/ui/pin-detail-cover";
import { HoverTooltip } from "@curolia/ui/tooltip";
import {
  CloudDrizzleIcon,
  CloudFogIcon,
  CloudLightningIcon,
  CloudRainIcon,
  CloudSunIcon,
  SnowflakeIcon,
  SunIcon,
  type LucideIcon,
} from "lucide-react";
import {
  openMeteoWeatherKindTooltip,
  type OpenMeteoPinSubtitle,
} from "./open-meteo-weather";

/** The icon for a WMO weather code, by the groups of `weatherCodeLabel`. */
export function openMeteoWeatherIcon(code: number): LucideIcon {
  if (code === 0) return SunIcon;
  if (code <= 3) return CloudSunIcon;
  if (code === 45 || code === 48) return CloudFogIcon;
  if (code >= 51 && code <= 57) return CloudDrizzleIcon;
  if (code >= 61 && code <= 67) return CloudRainIcon;
  if (code >= 71 && code <= 77) return SnowflakeIcon;
  if (code >= 80 && code <= 82) return CloudRainIcon;
  if (code >= 85 && code <= 86) return SnowflakeIcon;
  if (code >= 95) return CloudLightningIcon;
  return CloudSunIcon;
}

/** The weather at a pin as a badge: an icon and the temperature. */
export function OpenMeteoPinWeatherBadge({
  subtitle,
}: {
  subtitle: OpenMeteoPinSubtitle;
}) {
  const Icon = openMeteoWeatherIcon(subtitle.weatherCode);
  return (
    <HoverTooltip
      content={`${subtitle.label}. ${openMeteoWeatherKindTooltip(subtitle.kind)}`}
    >
      <PinDetailBadge icon={<Icon aria-label={subtitle.label} />}>
        {subtitle.temperature}
      </PinDetailBadge>
    </HoverTooltip>
  );
}

/** Holds the badge's place while the weather loads. */
export function OpenMeteoPinWeatherBadgePlaceholder() {
  return <PinDetailBadge loading />;
}

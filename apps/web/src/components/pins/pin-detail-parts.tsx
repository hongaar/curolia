/**
 * The parts of the pin details that only an open pin shows: the cover, the
 * badges and the trip. `PinDetailBody` loads this file when a pin is opened,
 * so their styles stay out of the map's first load.
 */
export {
  PinSequenceCompactNavSection,
  PinTripTimelineSection,
} from "@/components/pins/pin-sequence-nav-section";
export {
  OpenMeteoPinWeatherBadge,
  OpenMeteoPinWeatherBadgePlaceholder,
} from "@curolia/plugin-open-meteo/pin-weather-badge";
export {
  PinDetailBadge,
  PinDetailBadgeRow,
  PinDetailCover,
  PinDetailMeta,
  PinDetailText,
} from "@curolia/ui/pin-detail-cover";

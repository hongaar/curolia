export const lastfmPluginMeta = {
  typeId: "lastfm",
  displayName: "Last.fm",
  /**
   * Off: Last.fm only serves listening history to API keys whose owner has
   * Last.fm Pro; keep code for later. See https://github.com/hongaar/curolia/issues/332
   */
  implemented: false,
} as const;

package com.leverfall.musichud.core;

/**
 * Immutable snapshot of the currently playing system media track.
 * Author: by leverfall_
 */
public record MediaInfo(
        String title,
        String artist,
        boolean playing,
        boolean available
) {
    public static final MediaInfo EMPTY = new MediaInfo("", "", false, false);

    public boolean hasTrack() {
        return available && title != null && !title.isBlank();
    }
}

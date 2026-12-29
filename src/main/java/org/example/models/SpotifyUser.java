package org.example.models;

import com.fasterxml.jackson.annotation.JsonProperty;

public record SpotifyUser(
        @JsonProperty("id") String id,
        @JsonProperty("display_name") String displayName
) {
}

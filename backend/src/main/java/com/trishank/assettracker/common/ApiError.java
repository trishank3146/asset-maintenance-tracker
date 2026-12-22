package com.trishank.assettracker.common;

import java.time.Instant;
import java.util.Map;

/** The JSON body returned for every error, so the front end can handle errors in one way. */
public record ApiError(Instant timestamp, int status, String error, String message, Map<String, String> fieldErrors) {

    public static ApiError of(int status, String error, String message) {
        return new ApiError(Instant.now(), status, error, message, Map.of());
    }
}

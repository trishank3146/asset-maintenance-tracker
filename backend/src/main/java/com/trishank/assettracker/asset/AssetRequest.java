package com.trishank.assettracker.asset;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

/** Body for creating or updating an asset. Validated before it reaches the service. */
public record AssetRequest(
        @NotBlank(message = "assetTag is required")
        @Size(max = 30, message = "assetTag must be at most 30 characters")
        @Pattern(regexp = "[A-Za-z0-9-]+", message = "assetTag may contain only letters, digits and '-'")
        String assetTag,

        @NotBlank(message = "name is required")
        @Size(max = 120, message = "name must be at most 120 characters")
        String name,

        @NotNull(message = "type is required")
        AssetType type,

        @NotBlank(message = "location is required")
        @Size(max = 120, message = "location must be at most 120 characters")
        String location,

        @NotNull(message = "criticality is required")
        Criticality criticality,

        @PastOrPresent(message = "installDate cannot be in the future")
        LocalDate installDate,

        /** Optional on create (defaults to ACTIVE); used on update to retire or reactivate. */
        AssetStatus status
) {
    /** Removes spaces around the tag before validation, so " hvac-0100 " is accepted. */
    public AssetRequest {
        assetTag = assetTag == null ? null : assetTag.strip();
    }
}

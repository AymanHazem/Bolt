package com.bolt.dto;

public record AliasAvailabilityResponse(
        String alias,
        boolean available,
        Reason reason
) {
    public enum Reason {
        AVAILABLE,
        TAKEN,
        INVALID_FORMAT
    }
}

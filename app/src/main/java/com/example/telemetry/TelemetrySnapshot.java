package com.example.telemetry;

/**
 * Immutable payload representing telemetry received strictly from a documented,
 * developer-authorized game telemetry SDK.
 */
public final class TelemetrySnapshot {

    public final String authorizedSource;
    public final String sessionState;
    public final String sdkVersion;
    public final long timestampMs;

    public TelemetrySnapshot(
            String authorizedSource,
            String sessionState,
            String sdkVersion,
            long timestampMs
    ) {
        this.authorizedSource = authorizedSource;
        this.sessionState = sessionState;
        this.sdkVersion = sdkVersion;
        this.timestampMs = timestampMs;
    }
}

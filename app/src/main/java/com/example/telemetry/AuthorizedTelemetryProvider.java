package com.example.telemetry;

/**
 * Clean modular data-binding contract prepared strictly for documented,
 * developer-authorized game telemetry APIs.
 * Prohibits memory reading, packet sniffing, or unauthorized game modification.
 */
public interface AuthorizedTelemetryProvider {

    boolean isAuthorizedSdkBound();

    String getAdapterDescriptor();

    TelemetrySnapshot getLatestSnapshot();

    void registerListener(TelemetryListener listener);

    void unregisterListener(TelemetryListener listener);

    interface TelemetryListener {
        void onTelemetryUpdated(TelemetrySnapshot snapshot);
    }
}

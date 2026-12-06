package com.example.telemetry;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Default standby adapter for AuthorizedTelemetryProvider.
 * Reports unbound state until a documented, developer-authorized telemetry SDK is integrated.
 */
public final class DefaultTelemetryAdapter implements AuthorizedTelemetryProvider {

    private final Set<TelemetryListener> listeners = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private volatile TelemetrySnapshot latestSnapshot = new TelemetrySnapshot(
            "NONE",
            "STANDBY (NO AUTHORIZED SDK BOUND)",
            "INTERFACE v1.0",
            System.currentTimeMillis()
    );

    @Override
    public boolean isAuthorizedSdkBound() {
        return false;
    }

    @Override
    public String getAdapterDescriptor() {
        return "MODULAR TELEMETRY BOUNDARY // READ-ONLY AUTHORIZED SDK READY";
    }

    @Override
    public TelemetrySnapshot getLatestSnapshot() {
        return latestSnapshot;
    }

    public void publishAuthorizedSnapshot(TelemetrySnapshot snapshot) {
        if (snapshot == null) {
            return;
        }
        this.latestSnapshot = snapshot;
        for (TelemetryListener listener : listeners) {
            listener.onTelemetryUpdated(snapshot);
        }
    }

    @Override
    public void registerListener(TelemetryListener listener) {
        if (listener != null) {
            listeners.add(listener);
            listener.onTelemetryUpdated(latestSnapshot);
        }
    }

    @Override
    public void unregisterListener(TelemetryListener listener) {
        if (listener != null) {
            listeners.remove(listener);
        }
    }
}

package com.dframework.connectors;

import java.io.IOException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import com.dframework.core.plugin.PluginServices;

/**
 * The REST API tab's work, the same in Swing and JavaFX: starting and stopping the sample API, and sending
 * requests, each recorded in the audit log without headers or bodies, and with secrets in addresses hidden.
 */
public final class ApiDesk implements AutoCloseable {

    private final PluginServices services;
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(RestCall.TIMEOUT_SECONDS))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    private SampleApi api;

    public ApiDesk(PluginServices services) {
        this.services = services;
    }

    /**
     * Starts the sample API on {@code port}.
     *
     * @throws IOException with a plain message if it can't, such as when the port is taken
     */
    public synchronized SampleApi startSampleApi(int port) throws IOException {
        if (api != null) {
            return api;
        }
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("port", port);
        try {
            api = SampleApi.start(port);
            d.put("address", api.base());
            d.put("outcome", "started");
            services.audit(ConnectorsDemoInfo.API_START_ACTION, d);
            return api;
        } catch (IOException e) {
            d.put("outcome", "failed");
            d.put("reason", e.getMessage());
            services.audit(ConnectorsDemoInfo.API_START_ACTION, d);
            throw e;
        }
    }

    /** Stops the sample API, if this started it. */
    public synchronized void stopSampleApi() {
        if (api != null) {
            int port = api.port();
            api.close();
            api = null;
            Map<String, Object> d = new LinkedHashMap<>();
            d.put("port", port);
            d.put("outcome", "stopped");
            services.audit(ConnectorsDemoInfo.API_STOP_ACTION, d);
        }
    }

    /** The sample API this started, while it runs. */
    public synchronized Optional<SampleApi> sampleApi() {
        return Optional.ofNullable(api);
    }

    /**
     * Sends {@code call}, on a background thread, and records it.
     *
     * @throws RestCall.Problem with a plain message if it couldn't be sent or nothing answered
     */
    public RestCall.Response send(RestCall call) throws RestCall.Problem, InterruptedException {
        Map<String, Object> d = new LinkedHashMap<>(call.details());
        d.put("command", call.method() + " " + Secrets.address(call.address()));
        long start = System.nanoTime();
        try {
            RestCall.Response r = call.send(client);
            d.put("status", r.status());
            d.put("outcome", r.status() < 400 ? "ok" : "error " + r.status());
            d.put("durationMs", r.durationMs());
            services.audit(ConnectorsDemoInfo.REQUEST_ACTION, d);
            return r;
        } catch (RestCall.Problem p) {
            d.put("outcome", "failed");
            d.put("durationMs", (System.nanoTime() - start) / 1_000_000);
            d.put("reason", p.getMessage());
            services.audit(ConnectorsDemoInfo.REQUEST_ACTION, d);
            throw p;
        }
    }

    @Override
    public void close() {
        stopSampleApi();
    }
}

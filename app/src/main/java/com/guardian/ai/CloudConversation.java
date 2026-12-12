package com.guardian.ai;

import android.os.SystemClock;
import java.io.*;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

 /** Explicit foreground-only development session. No stored tokens, redirects or remote action execution. */
public final class CloudConversation implements AutoCloseable {
    private final URL endpoint;
    private final String token;
    private final boolean allowModel;
    private volatile boolean closed;
    private HttpsURLConnection active;
    public CloudConversation(String endpoint, String token, boolean allowModel) throws Exception {
        URI uri = new URI(endpoint.trim());
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null ||
                uri.getRawUserInfo() != null || uri.getRawQuery() != null || uri.getRawFragment() != null ||
                !"/v1/converse".equals(uri.getPath()))
            throw new IllegalArgumentException("Use the HTTPS /v1/converse endpoint.");
        if (!token.matches("[A-Za-z0-9_-]{32,256}")) throw new IllegalArgumentException("Invalid development token.");
        this.endpoint = uri.toURL();
        this.token = token;
        this.allowModel = allowModel;
    }
    public static final class Result {
        public final List<String> topics;
        public final String mode;
        Result(List<String> topics, String mode) { this.topics = topics; this.mode = mode; }
    }
    public Result ask(String message, HealthSnapshot snapshot, List<String> previous) throws Exception {
        if (closed || message.length() > 2000 || message.trim().isEmpty()) throw new IOException("Session unavailable");
        long age = System.currentTimeMillis() - snapshot.timestamp;
        if (age < -30000 || age > 300000) throw new IOException("Stale device sample");
        JSONObject body = new JSONObject();
        body.put("message", message);
        body.put("telemetry", TelemetryContract.encode(snapshot));
        body.put("previous_topics", new JSONArray(previous));
        body.put("allow_model", allowModel);
        byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
        HttpsURLConnection connection = (HttpsURLConnection) endpoint.openConnection();
        synchronized (this) {
            if (closed) { connection.disconnect(); throw new IOException("Session closed"); }
            active = connection;
        }
        long deadline = SystemClock.elapsedRealtime() + 15000;
        try {
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(10000);
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Authorization", "Bearer " + token);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("Accept", "application/json");
            connection.setDoOutput(true);
            connection.setFixedLengthStreamingMode(payload.length);
            if (closed) throw new IOException("Session closed");
            try (OutputStream out = connection.getOutputStream()) { out.write(payload); }
            if (closed || connection.getResponseCode() != 200) throw new IOException("Backend unavailable");
            ByteArrayOutputStream data = new ByteArrayOutputStream();
            try (InputStream in = connection.getInputStream()) {
                byte[] chunk = new byte[4096];
                int n;
                while ((n = in.read(chunk)) != -1) {
                    if (closed || SystemClock.elapsedRealtime() > deadline || data.size() + n > 65536)
                        throw new IOException("Response unavailable");
                    data.write(chunk, 0, n);
                }
            }
            JSONObject response = new JSONObject(data.toString("UTF-8"));
            JSONObject assessment = response.getJSONObject("assessment");
            if (assessment.getLong("timestamp_ms") != snapshot.timestamp ||
                    !Arrays.asList("attention", "limited", "no_flags").contains(assessment.getString("status")))
                throw new IOException("Invalid assessment");
            String mode = response.getString("mode");
            if (!"local".equals(mode) && !("model_routed".equals(mode) && allowModel))
                throw new IOException("Invalid mode");
            JSONArray arr = response.getJSONArray("topics");
            if (arr.length() > 6) throw new IOException("Invalid topics");
            List<String> topics = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) topics.add(arr.getString(i));
            if (!TopicPolicy.valid(topics)) throw new IOException("Invalid topics");
            // Ignore remote reply text and all proposed actions. Local policy and measured data render the answer.
            if (closed) throw new IOException("Session closed");
            return new Result(topics, mode);
        } finally {
            connection.disconnect();
            synchronized (this) { if (active == connection) active = null; }
        }
    }
    @Override public synchronized void close() {
        closed = true;
        if (active != null) active.disconnect();
    }
}

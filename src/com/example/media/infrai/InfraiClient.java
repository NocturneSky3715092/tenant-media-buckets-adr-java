package com.example.media.infrai;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class InfraiClient {
    private final HttpClient httpClient;
    private final String baseUrl;
    private final String apiKey;

    public final Storage storage;
    public final Account account;

    public InfraiClient(String baseUrl, String apiKey) {
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
        this.storage = new Storage();
        this.account = new Account();
    }

    public final class Storage {
        public final Bucket bucket = new Bucket();
        public final ObjectOps object = new ObjectOps();

        public final class Bucket {
            public Envelope delete(String bucket) {
                return call("DELETE", "/v1/storage/bucket/delete/" + encode(bucket), null);
            }

            public Envelope create(String name, String idempotencyKey) {
                String body = "{" +
                        jsonField("name", name) + "," +
                        jsonField("idempotency_key", idempotencyKey) +
                        "}";
                return call("POST", "/v1/storage/bucket/create", body);
            }
        }

        public final class ObjectOps {
            public Envelope head(String bucket, String key) {
                return call("GET", "/v1/storage/object/head/" + encode(bucket) + "/" + encode(key), null);
            }

            public Envelope presign(String bucket, String key, String op, int expiresSeconds, String contentType, long maxBytes, String idempotencyKey) {
                String body = "{" +
                        jsonField("op", op) + "," +
                        numericField("expires_seconds", expiresSeconds) + "," +
                        jsonField("content_type", contentType) + "," +
                        numericField("max_bytes", maxBytes) + "," +
                        jsonField("idempotency_key", idempotencyKey) +
                        "}";
                return call("POST", "/v1/storage/object/presign/" + encode(bucket) + "/" + encode(key), body);
            }
        }
    }

    public final class Account {
        public final Keys keys = new Keys();

        public final class Keys {
            public Envelope create(String projectId, String name, String scopesJson, String idempotencyKey) {
                StringBuilder body = new StringBuilder("{");
                boolean first = true;
                if (projectId != null && !projectId.isBlank()) {
                    body.append(jsonField("project_id", projectId));
                    first = false;
                }
                if (!first) {
                    body.append(',');
                }
                body.append(jsonField("name", name)).append(',');
                body.append(rawField("scopes", scopesJson)).append(',');
                body.append(jsonField("idempotency_key", idempotencyKey)).append('}');
                return call("POST", "/v1/account/keys/create", body.toString());
            }

            public Envelope revoke(String id) {
                return call("DELETE", "/v1/account/keys/revoke/" + encode(id), null);
            }
        }
    }

    private Envelope call(String method, String path, String body) {
        int attempts = 0;
        while (true) {
            attempts++;
            try {
                HttpRequest.Builder builder = HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl + path))
                        .timeout(Duration.ofSeconds(30))
                        .header("Authorization", "Bearer " + apiKey)
                        .header("Accept", "application/json");
                if (body != null) {
                    builder.header("Content-Type", "application/json");
                }
                builder.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
                HttpResponse<String> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
                Envelope envelope = Envelope.parse(response.body(), response.statusCode());
                if (!envelope.ok()) {
                    if (response.statusCode() == 429 && attempts < 4) {
                        sleepBeforeRetry(response.headers().firstValue("Retry-After").orElse(null), attempts);
                        continue;
                    }
                    throw new InfraiException(envelope.errorCode(), envelope.errorMessage(), response.statusCode());
                }
                return envelope;
            } catch (IOException | InterruptedException e) {
                throw new RuntimeException("HTTP call failed", e);
            }
        }
    }

    private void sleepBeforeRetry(String retryAfter, int attempts) {
        long millis;
        if (retryAfter != null && !retryAfter.isBlank()) {
            millis = Long.parseLong(retryAfter) * 1000L;
        } else {
            millis = (long) Math.pow(2, attempts) * 250L;
        }
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        }
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static String jsonField(String name, String value) {
        return "\"" + name + "\":\"" + escape(value) + "\"";
    }

    private static String numericField(String name, long value) {
        return "\"" + name + "\":" + value;
    }

    private static String rawField(String name, String rawJson) {
        return "\"" + name + "\":" + rawJson;
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    public static final class Envelope {
        private final boolean ok;
        private final int statusCode;
        private final String json;

        private Envelope(boolean ok, int statusCode, String json) {
            this.ok = ok;
            this.statusCode = statusCode;
            this.json = json == null ? "" : json;
        }

        public static Envelope parse(String json, int statusCode) {
            boolean ok = json != null && json.contains("\"ok\":true");
            return new Envelope(ok, statusCode, json);
        }

        public boolean ok() {
            return ok;
        }

        public int statusCode() {
            return statusCode;
        }

        public String requireString(String fieldName) {
            Pattern pattern = Pattern.compile("\\\"" + Pattern.quote(fieldName) + "\\\"\\s*:\\s*\\\"([^\\\"]*)\\\"");
            Matcher matcher = pattern.matcher(json);
            if (!matcher.find()) {
                throw new IllegalStateException("Missing field: " + fieldName);
            }
            return matcher.group(1);
        }

        public boolean readBoolean(String fieldName) {
            Pattern pattern = Pattern.compile("\\\"" + Pattern.quote(fieldName) + "\\\"\\s*:\\s*(true|false)");
            Matcher matcher = pattern.matcher(json);
            if (!matcher.find()) {
                return false;
            }
            return Boolean.parseBoolean(matcher.group(1));
        }

        public String errorCode() {
            return optionalString("code");
        }

        public String errorMessage() {
            return optionalString("message");
        }

        private String optionalString(String fieldName) {
            Pattern pattern = Pattern.compile("\\\"" + Pattern.quote(fieldName) + "\\\"\\s*:\\s*\\\"([^\\\"]*)\\\"");
            Matcher matcher = pattern.matcher(json);
            return matcher.find() ? matcher.group(1) : "";
        }
    }
}

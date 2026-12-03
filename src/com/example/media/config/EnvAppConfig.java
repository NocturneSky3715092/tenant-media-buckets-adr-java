package com.example.media.config;

public final class EnvAppConfig implements AppConfig {
    @Override
    public String apiKey() {
        String value = System.getenv("INFRAI_API_KEY");
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("INFRAI_API_KEY is required");
        }
        return value;
    }

    @Override
    public String baseUrl() {
        return "https://api.infrai.cc";
    }

    @Override
    public String projectId() {
        String value = System.getenv("INFRAI_PROJECT_ID");
        return value == null ? "" : value;
    }

    @Override
    public String bucketPrefix() {
        String value = System.getenv("MEDIA_BUCKET_PREFIX");
        return (value == null || value.isBlank()) ? "media-tenant" : value;
    }

    @Override
    public int uploadUrlExpirySeconds() {
        return 900;
    }
}

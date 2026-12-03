package com.example.media.config;

public interface AppConfig {
    String apiKey();
    String baseUrl();
    String projectId();
    String bucketPrefix();
    int uploadUrlExpirySeconds();
}

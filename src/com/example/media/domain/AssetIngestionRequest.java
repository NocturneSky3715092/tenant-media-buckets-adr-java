package com.example.media.domain;

public record AssetIngestionRequest(
        String tenantId,
        String assetId,
        String contentType,
        long maxBytes,
        String sourceKey,
        String processedKey
) {
}

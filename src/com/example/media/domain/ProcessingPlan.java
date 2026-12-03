package com.example.media.domain;

public record ProcessingPlan(
        String bucketName,
        String uploadUrl,
        String uploadMethod,
        String jobStatus,
        String sourceKey,
        String processedKey
) {
}

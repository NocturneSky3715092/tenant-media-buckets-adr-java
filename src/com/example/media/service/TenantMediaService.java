package com.example.media.service;

import com.example.media.config.AppConfig;
import com.example.media.domain.AssetIngestionRequest;
import com.example.media.domain.OffboardingResult;
import com.example.media.domain.ProcessingPlan;
import com.example.media.domain.TenantOnboardingResult;
import com.example.media.infrai.InfraiClient;

public final class TenantMediaService {
    private final InfraiClient infrai;
    private final AppConfig config;

    public TenantMediaService(InfraiClient infrai, AppConfig config) {
        this.infrai = infrai;
        this.config = config;
    }

    public TenantOnboardingResult onboardTenant(String tenantId) {
        String bucketName = bucketNameFor(tenantId);
        String setupId = "tenant-setup-" + tenantId;
        infrai.storage.bucket.create(bucketName, setupId);

        String scopes = "[\"storage\"]";
        InfraiClient.Envelope keyEnvelope = infrai.account.keys.create(
                config.projectId(),
                "tenant-upload-" + tenantId,
                scopes,
                setupId + "-key"
        );
        String keyId = keyEnvelope.requireString("id");
        String apiKey = keyEnvelope.requireString("key");
        return new TenantOnboardingResult(bucketName, keyId, apiKey);
    }

    public ProcessingPlan prepareIngestion(AssetIngestionRequest request) {
        String bucketName = bucketNameFor(request.tenantId());
        InfraiClient.Envelope presign = infrai.storage.object.presign(
                bucketName,
                request.sourceKey(),
                "put",
                config.uploadUrlExpirySeconds(),
                request.contentType(),
                request.maxBytes(),
                "ingest-" + request.tenantId() + "-" + request.assetId()
        );
        String uploadUrl = presign.requireString("url");

        InfraiClient.Envelope head = infrai.storage.object.head(bucketName, request.processedKey());
        String jobStatus = decideProcessing(head.readBoolean("found"));

        return new ProcessingPlan(
                bucketName,
                uploadUrl,
                "PUT",
                jobStatus,
                request.sourceKey(),
                request.processedKey()
        );
    }

    public OffboardingResult offboardTenant(String tenantId, String bucketName, String tenantKeyId) {
        String normalizedBucket = bucketName == null || bucketName.isBlank() ? bucketNameFor(tenantId) : bucketName;
        infrai.account.keys.revoke(tenantKeyId);
        infrai.storage.bucket.delete(normalizedBucket);
        return new OffboardingResult(normalizedBucket, tenantKeyId);
    }

    public String decideProcessing(boolean processedAssetExists) {
        return processedAssetExists ? "ALREADY_DELIVERABLE" : "QUEUE_TRANSCODE";
    }

    private String bucketNameFor(String tenantId) {
        return (config.bucketPrefix() + "-" + tenantId).toLowerCase();
    }
}

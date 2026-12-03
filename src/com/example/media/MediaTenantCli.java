package com.example.media;

import com.example.media.config.AppConfig;
import com.example.media.config.EnvAppConfig;
import com.example.media.domain.AssetIngestionRequest;
import com.example.media.domain.OffboardingResult;
import com.example.media.domain.ProcessingPlan;
import com.example.media.domain.TenantOnboardingResult;
import com.example.media.infrai.InfraiClient;
import com.example.media.service.TenantMediaService;

public final class MediaTenantCli {
    public static void main(String[] args) {
        AppConfig config = new EnvAppConfig();
        InfraiClient infrai = new InfraiClient(config.baseUrl(), config.apiKey());
        TenantMediaService service = new TenantMediaService(infrai, config);

        String tenantId = "creator-uk-01";
        TenantOnboardingResult onboarding = service.onboardTenant(tenantId);
        System.out.println("ONBOARDED bucket=" + onboarding.bucketName() + " keyId=" + onboarding.tenantKeyId());

        AssetIngestionRequest request = new AssetIngestionRequest(
                tenantId,
                "launch-trailer",
                "video/mp4",
                250_000_000L,
                "raw/launch-trailer.mp4",
                "processed/launch-trailer/hls/master.m3u8"
        );
        ProcessingPlan plan = service.prepareIngestion(request);
        System.out.println("UPLOAD method=" + plan.uploadMethod() + " url=" + plan.uploadUrl());
        System.out.println("PROCESSING status=" + plan.jobStatus());

        OffboardingResult offboarding = service.offboardTenant(tenantId, onboarding.bucketName(), onboarding.tenantKeyId());
        System.out.println("OFFBOARDED bucket=" + offboarding.bucketName() + " revokedKeyId=" + offboarding.revokedKeyId());
    }
}

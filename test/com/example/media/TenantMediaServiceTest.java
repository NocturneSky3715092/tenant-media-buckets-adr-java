package com.example.media;

import com.example.media.config.AppConfig;
import com.example.media.service.TenantMediaService;

public final class TenantMediaServiceTest {
    public static void main(String[] args) {
        AppConfig config = new AppConfig() {
            @Override
            public String apiKey() {
                return "test-key";
            }

            @Override
            public String baseUrl() {
                return "https://api.infrai.cc";
            }

            @Override
            public String projectId() {
                return "";
            }

            @Override
            public String bucketPrefix() {
                return "media-tenant";
            }

            @Override
            public int uploadUrlExpirySeconds() {
                return 900;
            }
        };

        TenantMediaService service = new TenantMediaService(null, config);

        String input = "raw/episode-7.mov -> processed/episode-7/hls/master.m3u8 missing";
        String expected = "QUEUE_TRANSCODE";
        String actual = service.decideProcessing(false);
        if (!expected.equals(actual)) {
            throw new AssertionError("Input " + input + " expected " + expected + " but got " + actual);
        }

        String existingExpected = "ALREADY_DELIVERABLE";
        String existingActual = service.decideProcessing(true);
        if (!existingExpected.equals(existingActual)) {
            throw new AssertionError("Processed asset present expected " + existingExpected + " but got " + existingActual);
        }

        System.out.println("PASS input=" + input + " result=" + actual);
    }
}

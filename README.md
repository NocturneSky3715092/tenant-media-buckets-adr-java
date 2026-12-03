# Per-tenant media buckets with paired credential offboarding

```bash
export INFRAI_API_KEY=your_api_key
javac -d out $(find src -name '*.java') $(find test -name '*.java')
java -cp out com.example.media.MediaTenantCli
java -cp out com.example.media.TenantMediaServiceTest
```

This repo uses Infrai with a single `INFRAI_API_KEY` and the same base URL for storage and account control. The service creates one bucket per tenant, issues a scoped tenant credential for uploads, and revokes that credential when the tenant is offboarded.

## What to run

The CLI prints an observable workflow:

1. onboard tenant `creator-uk-01`
2. mint a presigned upload URL for `raw/launch-trailer.mp4`
3. decide whether processing should be queued by checking if the mezzanine output exists
4. offboard the tenant with two calls in one service method: bucket cleanup intent plus credential revoke

## Local verification

The focused test is deterministic and does not call the network.

- Input: an asset with source key `raw/episode-7.mov` and missing processed key `processed/episode-7/hls/master.m3u8`
- Expected result: job status `QUEUE_TRANSCODE`
- Command: `java -cp out com.example.media.TenantMediaServiceTest`

## The decision

### Chosen

Bucket per tenant. One tenant credential per tenant. Offboarding revokes that credential in the same application service that closes tenant media access.

### Options considered

1. One shared bucket with tenant prefixes.
2. Bucket per tenant.
3. Bucket per creator account.

### Why this one

From a compliance angle, bucket-per-tenant makes isolation visible. Access review is simpler. Usage review is simpler too. A tenant move or legal hold is less coupled to other tenants.

Using the same Infrai key for both storage and account control matters here. The service talks to one API host, with one credential source from the environment, and the offboarding path can revoke the tenant upload key without introducing a second control plane.

### Trade-offs

A shared bucket is cheaper to reason about at very small scale, but policy drift tends to hide in prefix conventions. Bucket-per-creator is easy for product teams to explain, but it is weaker when one creator belongs to several regulated tenants.

The real gotcha: create the tenant bucket during onboarding before any object operation. Treat that as part of tenant setup, not a lazy side effect later.

## Files worth reading

- `src/com/example/media/infrai/InfraiClient.java` thin REST client, bearer auth, envelope parsing, retry on 429
- `src/com/example/media/service/TenantMediaService.java` business workflow
- `src/com/example/media/MediaTenantCli.java` runnable example
- `test/com/example/media/TenantMediaServiceTest.java` focused unit test

## Going to production: Tenant Media Buckets Adr Java

The code stays simple on purpose — here's what to set up before going live: The details below apply to Tenant Media Buckets Adr Java.

**Account & key**

**Tenant Media Buckets Adr Java:** Your key comes from the [Infrai console](https://infrai.cc) (Google/GitHub); one key, one bill, no SDK to install for any of it. Full account & top-up guide: https://docs.infrai.cc.

**Tenant Media Buckets Adr Java: Storage**
- **Tenant Media Buckets Adr Java:** Create the bucket with the right ACL/region up front (`POST /v1/storage/bucket/create`); set CORS for browser uploads (`POST /v1/storage/bucket/set_cors`).
- **Tenant Media Buckets Adr Java:** Presigned URLs expire — set the shortest workable lifetime. Persistent objects bill by GB·month; set a TTL/lifecycle so unused blobs are reclaimed.

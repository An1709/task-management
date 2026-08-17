# Backend local object storage

Attachment uploads use MinIO in local development. From the repository root:

```powershell
Copy-Item .env.example .env.local
docker compose --env-file .env.local -f docker-compose.minio.yml up -d
docker compose --env-file .env.local -f docker-compose.minio.yml ps
```

The MinIO health endpoint is `http://localhost:9000/minio/health/live`; the local console is `http://localhost:9001`.

Before starting Spring Boot, set the same values in its environment:

```powershell
$env:TASKFLOW_STORAGE_ENDPOINT = 'http://localhost:9000'
$env:TASKFLOW_STORAGE_ACCESS_KEY = 'taskflow-local-access'
$env:TASKFLOW_STORAGE_SECRET_KEY = 'taskflow-local-secret'
$env:TASKFLOW_STORAGE_BUCKET = 'taskflow-attachments'
./mvnw.cmd spring-boot:run
```

`AttachmentService` creates the configured bucket when the first file is uploaded. Use local-only credentials; do not commit `.env.local` or production credentials.

## Local development seed data

Run the backend with the `local` profile to create the idempotent TaskFlow demo dataset after Flyway has validated the local SQL Server schema:

```powershell
$env:SPRING_PROFILES_ACTIVE = 'local'
./mvnw.cmd spring-boot:run
```

The dataset creates Owner, Editor, Viewer, and outsider Users; one Project; memberships for the first three Users; one Task; and representative Comment, Attachment metadata, Notification, and WebhookSubscription rows. The outsider deliberately has no membership. All seed Users use the local-only password `TaskflowDemo123!`. The initializer is enabled by default only in the `local` profile. To run it in an explicit test profile, also set `TASKFLOW_SEED_ENABLED=true`. It is never enabled for the default or production profile. Re-running it does not duplicate its data.

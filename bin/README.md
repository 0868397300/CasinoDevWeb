# Semester4

## Local database configuration (SQL Server)

This repository **does not** commit developer-specific DB credentials.

### Option A (recommended): local override file
1. Copy `src/main/resources/application-local.properties.example` to `src/main/resources/application-local.properties`
2. Edit your `spring.datasource.url`, `username`, `password`

> `application-local.properties` is ignored by Git via `.gitignore`.

### Option B: environment variables
Set these variables before running:
- `DB_URL`
- `DB_USERNAME`
- `DB_PASSWORD`

## Run
- In STS: Run `Semester4Application`
- Or CLI: `mvn spring-boot:run`

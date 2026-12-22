# Film Festival Submission Portal (Lab 02)

Spring Boot REST API backed by PostgreSQL for managing filmmaker profiles (`FilmmakerProfile`) and their draft film entries (`FilmEntry`).

## Scope

Implemented for Lab 02:
- Base package: `edu.sst.filmfestivalsubmissionportal`
- Entry point: `FilmFestivalSubmissionPortalApplication`
- Spring application name: `Film Festival Submission Portal`
- Persisted `FilmmakerProfile` and `FilmEntry` JPA entities (`@ManyToOne` ownership from entry to profile)
- Spring Data JPA repositories with `findByEmailIgnoreCase`, `findDistinctByTag`, and `findByOwner_Id`
- Separate `CreateRequest`, `ReplaceRequest`, `PatchRequest`, and `Response` DTOs for both resources
- REST controllers and services for `/api/profiles` and `/api/listings`
- Input validation and HTTP status codes (`201`, `200`, `400`, `404`, `409`)

Intentionally out of scope for Lab 02:
- Authentication / authorization / JWT
- Pagination
- Global error handler (`@RestControllerAdvice`)
- Submission deadlines, screening links, poster uploads, jury assignments, publication, and notifications

## Prerequisites

- Java 17+ (built and verified with `<java.version>17</java.version>` on JDK 26)
- Maven 3.9+ (or the Maven installation in `~/.m2/wrapper/dists`)
- PostgreSQL running on `localhost:5432`

## Database Setup

Create the database:

```bash
createdb -h localhost film_festival
```

Default configuration in `src/main/resources/application.properties`:

```properties
spring.datasource.url=${DB_URL:jdbc:postgresql://localhost:5432/film_festival}
spring.datasource.username=${DB_USERNAME:${USER:postgres}}
spring.datasource.password=${DB_PASSWORD:}
spring.jpa.hibernate.ddl-auto=update
```

Override connection settings with environment variables when needed:

```bash
export DB_URL=jdbc:postgresql://localhost:5432/film_festival
export DB_USERNAME=postgres
export DB_PASSWORD=your_password
```

## Running the Application

```bash
mvn spring-boot:run
```

If running in an offline environment with cached dependencies, pass `-o`:

```bash
mvn -o spring-boot:run
```

The API listens on `http://localhost:8080` by default.

## Running Tests

```bash
mvn test
```

(Or `mvn -o test` offline.) Integration tests run with Spring Boot `MockMvc` against PostgreSQL inside rolled-back transactions.

## API Endpoints

### Filmmaker Profiles (`/api/profiles`)

| Method | Path | Controller Method | Success | Errors |
| --- | --- | --- | --- | --- |
| `POST` | `/api/profiles` | `create` | `201 Created` | `400`, `409` |
| `GET` | `/api/profiles` | `findAll` | `200 OK` | — |
| `GET` | `/api/profiles/{id}` | `findById` | `200 OK` | `404` |
| `PUT` | `/api/profiles/{id}` | `replace` | `200 OK` | `400`, `404`, `409` |
| `PATCH` | `/api/profiles/{id}` | `patch` | `200 OK` | `400`, `404`, `409` |
| `GET` | `/api/profiles/search?tag={tag}` | `searchByTag` | `200 OK` | `400` |

### Film Entries (`/api/listings`)

| Method | Path | Controller Method | Success | Errors |
| --- | --- | --- | --- | --- |
| `POST` | `/api/listings` | `create` | `201 Created` | `400`, `404` |
| `GET` | `/api/listings` | `findAll` | `200 OK` | — |
| `GET` | `/api/listings/{id}` | `findById` | `200 OK` | `404` |
| `PUT` | `/api/listings/{id}` | `replace` | `200 OK` | `400`, `404` |
| `PATCH` | `/api/listings/{id}` | `patch` | `200 OK` | `400`, `404` |
| `GET` | `/api/listings/search?tag={tag}` | `searchByTag` | `200 OK` | `400` |
| `GET` | `/api/listings/by-owner/{ownerId}` | `findByOwnerId` | `200 OK` | `404` |

Empty lists and searches with no matches return `200 OK` with `[]`.

## DTO Design & Update Semantics

- Separate request and response DTO records in `edu.sst.filmfestivalsubmissionportal.dto`:
  - `FilmmakerProfileCreateRequest`, `FilmmakerProfileReplaceRequest`, `FilmmakerProfilePatchRequest`, `FilmmakerProfileResponse`
  - `FilmEntryCreateRequest`, `FilmEntryReplaceRequest`, `FilmEntryPatchRequest`, `FilmEntryResponse`
- Entities never leave the persistence/service layers. `FilmEntryResponse` exposes `ownerId` instead of embedding the full `FilmmakerProfile` entity.
- Generated IDs are server-assigned and preserved on `PUT` and `PATCH`.
- Emails are trimmed and stored in lowercase so case-insensitive uniqueness is enforced both in the service (`findByEmailIgnoreCase`) and at the database constraint level (`uk_filmmaker_profiles_email`). Updating a profile with its own email succeeds; colliding with another profile returns `409 Conflict`.
- Tags are trimmed, validated against null/blank values and a 60-character limit, and deduplicated case-insensitively while preserving insertion order and first-seen casing. Tag search uses case-insensitive JPQL `SELECT DISTINCT ... WHERE LOWER(t) = LOWER(:tag)`.
- **`PUT` (full replace):** Requires all mandatory fields (`name`/`email` for profiles; `title`/`ownerId` for listings). Omitted or `null` optional fields (`bio`, `synopsis`, `tags`) replace existing values with `null` or `[]`.
- **`PATCH` (partial update) and explicit `null` handling:** Request DTOs use Java records, so an explicit JSON `null` deserializes the same as an omitted field. **Explicit `null` is treated as "leave unchanged" (ignored)**, preserving the existing field value.
  - Sending blank strings for required fields (`"name": "   "`, `"email": "   "`, `"title": "   "`) returns `400 Bad Request`.
  - Sending `"bio": ""` or `"synopsis": ""` clears the text field to `""`.
  - Sending `"tags": []` clears all tags.
- **Owner lookup:** `GET /api/listings/by-owner/{ownerId}` checks `profileRepository.existsById(ownerId)` first, returning `404 Not Found` if the profile does not exist and `200 OK` with `[]` if the profile exists with no entries.

## Sample Walkthrough (`curl`)

```bash
# 1. Create Mira Sen
curl -i -X POST http://localhost:8080/api/profiles \
  -H "Content-Type: application/json" \
  -d '{"name":"Mira Sen","email":"mira@example.test","bio":"Independent documentary filmmaker","tags":["documentary"]}'

# 2. Create Night Market under Mira Sen (replace 1 with returned id)
curl -i -X POST http://localhost:8080/api/listings \
  -H "Content-Type: application/json" \
  -d '{"title":"Night Market","synopsis":"Short documentary about an evening market","tags":["short-film"],"ownerId":1}'

# 3. Search by tag (mixed case)
curl -i "http://localhost:8080/api/profiles/search?tag=DoCuMeNtArY"
curl -i "http://localhost:8080/api/listings/search?tag=SHORT-FILM"

# 4. Retrieve listings by owner
curl -i http://localhost:8080/api/listings/by-owner/1

# 5. Partial update (explicit null leaves existing fields unchanged)
curl -i -X PATCH http://localhost:8080/api/profiles/1 \
  -H "Content-Type: application/json" \
  -d '{"name":null,"email":null,"bio":"Award-winning documentary filmmaker","tags":null}'
```

## Postman Collection

Import [`postman/film-festival-submission-portal.postman_collection.json`](postman/film-festival-submission-portal.postman_collection.json) into Postman. It defines `baseUrl`, `profileId`, and `listingId` collection variables and covers CRUD, tag search, owner lookup, `PATCH`/`PUT`, and error cases (`400`, `404`, `409`).

## Verification Results

- **Automated integration tests (`mvn -o test`):** 4/4 passed
  - `sampleWalkthroughWorksEndToEnd`
  - `profilePutReplacesFullEditableStateAndPatchPreservesUnspecifiedAndExplicitNullFields`
  - `listingPutAndPatchFollowUpdateAndOwnerRules`
  - `errorCasesReturnExpectedStatusCodesAndEmptySearchReturnsEmptyArray`
- **Live HTTP verification against PostgreSQL (port `8089`):**
  - `POST /api/profiles` (Mira Sen) -> `201` with DTO fields (`id: 18`)
  - `POST /api/listings` (Night Market) -> `201` with `ownerId: 18`
  - `GET /api/profiles/search?tag=DoCuMeNtArY` -> `200`, matched Mira Sen
  - `GET /api/listings/search?tag=SHORT-FILM` -> `200`, matched Night Market
  - `GET /api/profiles/search?tag=nonexistent` -> `200`, `[]`
  - `GET /api/listings/by-owner/18` -> `200`, returned Night Market
  - `GET /api/listings/by-owner/99999` -> `404`
  - `POST /api/profiles` with duplicate email `MIRA@example.test` -> `409`
  - `POST /api/profiles` with blank name and invalid email -> `400`
  - `GET /api/profiles/99999` -> `404`
  - `PATCH /api/profiles/18` with explicit `null` for `name`, `email`, `tags` and updated `bio` -> `200`, preserved `name`, `email`, `tags`
  - Stopped and restarted the server, then verified `GET /api/profiles/18` and `GET /api/listings/by-owner/18` returned the updated records intact.
  - Truncated verification rows afterward so the database starts clean.

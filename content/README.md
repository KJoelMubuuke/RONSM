# Content

Lessons, academic materials, free question papers and premium guides: uploading, review and publication, premium access checks, search and discovery.

## Main parts

- `domain.Resource` — the shared lifecycle Draft → Submitted for review → Approved → Published → Archived (SRS 6.10)
- `ContentAuthoringService` — upload and edit (FR-018, FR-037, FR-051)
- `PublicationService` — review, rights confirmation, pricing, publishing, archiving (FR-019, FR-038, FR-049)
- `ContentAccessService` — open, download and preview; the single server-side premium check (FR-048)
- `ContentQueryService` (`api.ContentCatalog`) — browse, filter, search, recently added, featured, recommendations (SRS 6.6)
- Events: `ResourcePublished`, `ResourceArchived`, `ResourceAccessed`

## Facts

- **Depends on:** shared-kernel, curriculum, entitlements
- **SRS:** SRS 6.2 to 6.6, 6.10, 14.2; assumptions A-14 to A-19
- **Tests:** `mvn -pl content -am test`; every test is listed in [docs/TDD.md](../docs/TDD.md)

## Packages

```
com.learningplatform.content
├── api              used by other modules and the REST API: ids, ResourceSummary, events, and the value types
│                    the upload commands carry (ResourceDetails, Classification, ContentSource, DocumentFile,
│                    LessonMedia, StorageReference)
├── domain           business rules
├── application      use cases
│   └── port         interfaces the use cases need
└── infrastructure   in-memory and PostgreSQL implementations of the ports
```

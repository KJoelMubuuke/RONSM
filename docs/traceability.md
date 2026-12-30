# Requirements traceability

Each functional requirement in the SRS (section 6), and where it is implemented and tested. Test names
match [TDD.md](TDD.md); search the code for the FR id to find the exact place.

Status values:

- **Done**: implemented and covered by a test.
- **Partly**: the backend part exists but is not fully tested.
- **Client**: there is nothing for the backend to decide, so it belongs to the mobile app.

## 6.1 Registration and authentication

| FR | Requirement | Where | Tested by | Status |
|---|---|---|---|---|
| FR-001 | Register with email or phone | accounts `AuthenticationService.register` | `aStudentCanRegisterWithAnEmailAddressAndSignIn`, `…WithAPhoneNumber…` | Done |
| FR-002 | Sign in securely | `signIn`, `authenticate`, `Pbkdf2PasswordHasher` | `wrongPasswordAndUnknownContactAreDeniedAlike`, `sessionsExpire` | Done |
| FR-003 | Password reset | `requestPasswordReset`, `resetPassword` | `AuthenticationServiceTest.PasswordReset`, `aForgottenPasswordIsResetAndTheStudentIsAlerted` | Done |
| FR-004 | Edit profile | `ProfileService.changeDisplayName` | `aUserCanChangeTheirDisplayName` | Done |
| FR-005 | Select education level | `ProfileService.selectEducationLevel` | `aStudentSelectsAnExistingEducationLevel` | Done |
| FR-006 | Select preferred subjects | `ProfileService.selectPreferredSubjects` | `aStudentSelectsPreferredSubjects` | Done |
| FR-007 | Secure logout | `AuthenticationService.signOut` | `signingOutEndsTheSession` | Done |
| FR-008 | Request account deletion | `ProfileService.requestAccountDeletion` | `requestingDeletionEndsSessionsAndBlocksSignIn` | Done |
| FR-009 | Role-based permissions | `Actor.requireAnyOf`, used in every service | `ActorTest`, every "only administrators…" test | Done |

Over HTTP, the same requirements are reached through the REST API ([rest-api/README.md](../rest-api/README.md)).
These tests start the real server:

| FR | Endpoint | HTTP test |
|---|---|---|
| FR-001 | `POST /api/auth/register` | `AuthenticationApiTest.Registration` |
| FR-002 | `POST /api/auth/sign-in`, `GET /api/auth/session` | `AuthenticationApiTest.SignInAndSessions` |
| FR-003 | `POST /api/auth/password-reset`, `…/confirm` | `AuthenticationApiTest.PasswordReset` |
| FR-004 | `PUT /api/me/display-name` | `theStudentChangesTheirDisplayName` |
| FR-005 | `PUT /api/me/education-level` | `theStudentSelectsTheirClass`, `onlyLevelsTheCurriculumOffersCanBeSelected` |
| FR-006 | `PUT /api/me/preferred-subjects` | `theStudentChoosesPreferredSubjects` |
| FR-007 | `POST /api/auth/sign-out` | `signingOutEndsTheSession` |
| FR-008 | `DELETE /api/me`, `GET /api/admin/deletion-requests` | `askingToDeleteTheAccountClosesItAtOnce`, `administratorsSeeWhoAskedForTheirAccountToBeDeleted` |
| FR-009 | `PUT /api/admin/users/{userId}/role`; 403 for a role that is not allowed | `UserAdminApiTest` |
| FR-027, SRS 5.1 to 5.3 | `GET`, `POST` and `PUT` under `/api/curriculum` (levels, subjects, topics) | `CurriculumApiTest` |
| FR-010, FR-011, FR-021, FR-031 to FR-033, FR-040, FR-053 to FR-056 | `GET /api/content` with filters | `ContentCatalogueApiTest.papersAreFilteredByLevelSubjectYearAndType`, `ContentPublicationApiTest.aLessonGoesFromDraftToPublishedAndStudentsFindIt` |
| FR-012, FR-036, FR-042, FR-064 | `GET /api/content/{kind}/{id}` | `aPremiumMaterialShowsItsPriceButOpensOnlyAfterAPurchase`, `unpublishedWorkIsInvisibleToStudents` |
| FR-013, FR-024, FR-034 | `POST /api/content/{kind}/{id}/open` | `ContentAccessApiTest.aStudentOpensAFreeLessonByItsVideo` |
| FR-018, FR-027, FR-037, FR-051 | `POST /api/content/{lessons,materials,question-papers,premium-guides}`, `PUT …/details`, `GET /api/content/mine` | `ContentAuthoringApiTest` |
| FR-019, FR-038, SRS 6.10, 16.1 | `POST /api/content/{kind}/{id}/{submit,approve,request-changes,confirm-rights,publish,archive}`, `GET /api/content/review-queue` | `ContentPublicationApiTest` |
| FR-020, FR-028, FR-049 | `PUT /api/content/{kind}/{id}/price`, `…/access` | `aResourceIsMadeFreeOrPremium`, `onlyAdministratorsSetPrices`, `makingAResourcePremiumNeedsAPrice` |
| FR-025, FR-035 | `POST /api/content/{kind}/{id}/download` | `freeQuestionPapersDownloadButLessonsDoNot` |
| FR-039 | `GET /api/content/question-papers/{id}/guides` | `theGuidesForAPaperAreListedWithThePaper` |
| FR-043 | `GET /api/content/premium-guides/{id}/preview` | `aGuidesFreePreviewNeedsNoPurchase`, `aGuideWithoutAPreviewHasNone` |
| FR-048 | the premium check behind `…/open` and `…/download` (403 without a purchase, or for a premium lesson without a running lesson pass, A-52) | `aPremiumMaterialShowsItsPriceButOpensOnlyAfterAPurchase`, `LessonPassApiTest.aPaidPassOpensEveryPremiumLesson` |
| FR-057 | `GET /api/content/featured`, `GET /api/content/recent`, `PUT …/featured` | `featuredAndRecentlyAddedWorkIsListed` |
| FR-044, FR-064 | `POST /api/purchases` | `PaymentApiTest.aPurchaseStartsAtThePriceShown`, `onlyStudentsBuyAndFreeResourcesAreNotSold` |
| FR-045, FR-066, FR-067, SRS 12.1 | `POST /api/purchases/{id}/payment`, `…/check` | `aVerifiedPaymentGivesTheGuide` |
| FR-050, FR-068 | `GET /api/purchases`, `GET /api/purchases/{id}`, `GET /api/admin/transactions`, `…/{id}` | `theHistoryHoldsTheStudentsOwnPurchasesNewestFirst`, `onlyTheBuyerOrAnAdministratorSeesAPurchase`, `administratorsSeeEveryTransactionWithItsStudent` |
| FR-065, A-38 | `GET /api/payments/options`; the test provider at `/api/test-payments` | `mobileMoneyIsOfferedThroughTheTestProvider`, `aWayToPayThatIsNotOfferedIsRefused`, `theTestProviderSettlesOnlyItsOwnPaymentsAndOnlyOnce`, `PaymentModeTest` |
| FR-069, A-22 | `POST /api/purchases/{id}/cancel`; declined or wrong-amount payments | `aDeclinedPaymentGivesNothing`, `aPaymentOfAnotherAmountFails`, `aStudentCancelsBeforePaying` |
| FR-072, A-20, A-26 | `POST /api/admin/transactions/{id}/refund`; an administrator's `…/check` | `anAdministratorRecordsARefundAndTheAccessEnds`, `anAdministratorChecksAPendingPaymentAgain` |
| FR-016, FR-026, FR-063 | `GET /api/learning/saved`, `PUT` and `DELETE /api/learning/saved/{kind}/{id}` | `LibraryApiTest` |
| FR-046, FR-047, A-18, A-20 | `GET /api/learning/purchased` | `aBoughtGuideIsInTheStudentsLibraryUntilItIsRefunded`, `aBoughtGuideStaysInTheLibraryAfterItIsArchived` |
| FR-059, FR-060 | `GET /api/learning/history` | `ProgressApiTest.aStudentSeesWhatTheyOpenedEachOnceAndTheLatestFirst`, `eachLineSaysWhenItWasOpenedAndHowFarTheLessonGot` |
| FR-014, A-28 | `GET /api/learning/lessons/{id}/progress`, `PUT …/position` | `aStudentResumesALessonWhereTheyStopped`, `aPositionIsKeptOnlyForALessonTheStudentOpened`, `aPositionMustBeWithinTheLesson` |
| FR-061, A-31 | `POST /api/learning/lessons/{id}/complete` | `aStudentCompletesALessonAndTheHistoryShowsIt`, `aCompletedLessonStaysCompletedFromItsFirstCompletion` |
| FR-062, A-30 | `GET /api/learning/dashboard` | `DashboardApiTest.theDashboardShowsWhatTheStudentOpenedSavedAndBought`, `theDashboardShowsTheFiveMostRecentlyOpened` |
| FR-058, SRS 8.1 | `GET /api/learning/recommended?type=&limit=` | `recommendationsFollowTheStudentsClassAndSubjectsNewestFirst`, `recommendationsCanBeOfOneKindAndFewer` |
| SRS 7.3 | every publication step is audited | `ContentPublicationApiTest.everyPublicationStepIsAudited` |

## 6.2 Recorded lessons

| FR | Requirement | Where | Tested by | Status |
|---|---|---|---|---|
| FR-010 | Browse lessons by subject and level | content `ContentQueryService.search`, `ContentQuery` | `lessonsAreBrowsedBySubjectAndLevel` | Done |
| FR-011 | Filter lessons by topic | `ContentQuery.onTopic` | `lessonsAreFilteredByTopic` | Done |
| FR-012 | Show title, subject, level, topic, duration, access | `ResourceSummary` | `aLessonSummaryShowsWhatTheAppDisplays` | Done |
| FR-013 | Play, pause, resume videos | `ContentAccessService.open` gives the video location; resume via FR-014 | `aStudentOpensAPublishedFreeResource` | Done (playback is the app's) |
| FR-014 | Remember last viewing position | learning `ProgressService.savePosition` | `ProgressServiceTest.ResumingLessons` | Done |
| FR-015 | Playback-speed controls | — | — | Client |
| FR-016 | Save lessons to favourites | learning `LibraryService.save` | `aStudentSavesLessonsAndMaterialsForLater` | Done |
| FR-017 | Subtitles or transcripts | `LessonMedia.transcript`, `ContentAccessService.transcript`, `GET /api/content/lessons/{id}/transcript`, Lesson Transcript screen | `ContentAccessServiceTest`, `ContentQueryServiceTest`, `ContentAccessApiTest` | Done |
| FR-018 | Authorised creators upload lessons | `ContentAuthoringService.createLesson` | `anUploadStartsAsTheCreatorsDraft`, `studentsCannotUploadContent` | Done |
| FR-019 | Administrator approval before publication | `Resource` workflow, `PublicationService` | `onlyAdministratorsApproveAndPublish`, `LessonTest.InvalidTransitions` | Done |
| FR-020 | Free and premium lessons | `AccessLevel`, `ContentAccessService` | `premiumContentNeedsAnEntitlement`, `freeAndPremiumAreDistinguished` | Done |

## 6.3 Academic materials

| FR | Requirement | Where | Tested by | Status |
|---|---|---|---|---|
| FR-021 | Browse materials by level, subject, topic | `ContentQuery` | `searchResultsCanBeFilteredBySubjectAndLevel`, `keywordSearchCoversEveryResourceType` | Done |
| FR-022 | PDF documents | `DocumentFormat.PDF` | used across content tests | Done |
| FR-023 | Images and other approved formats | `DocumentFormat.PNG/JPEG` (A-14) | — | Partly |
| FR-024 | Preview documents in the app | `ContentAccessService.open` | `aStudentOpensAPublishedFreeResource` | Done (viewer is the app's) |
| FR-025 | Download permitted materials | `ContentAccessService.download` | `freeQuestionPapersCanBeDownloaded`, `lessonsCannotBeDownloaded` | Done |
| FR-026 | Save materials for later | `LibraryService.save` | `aStudentSavesLessonsAndMaterialsForLater` | Done |
| FR-027 | Administrators categorise and update materials | `CurriculumService`, `ContentAuthoringService.updateDetails` | `CurriculumServiceTest`, `administratorsCanCorrectAPublishedResource` | Done |
| FR-028 | Distinguish free from premium | `ResourceSummary.accessLevel` | `freeAndPremiumAreDistinguished` | Done |
| FR-029 | Show publication or update dates | `ResourceSummary.publishedAt/updatedAt` | `publishingRecordsThePublicationDate`, `editingRecordsTheUpdateDate` | Done |

## 6.4 Free question papers

| FR | Requirement | Where | Tested by | Status |
|---|---|---|---|---|
| FR-030 | Question-paper library | `ContentQuery.ofType(QUESTION_PAPER)` | `papersAreFilteredBySubjectLevelAndYear` | Done |
| FR-031 | Filter papers by subject | `ContentQuery.inSubject` | `papersAreFilteredBySubjectLevelAndYear` | Done |
| FR-032 | Filter papers by level | `ContentQuery.atLevel` | same | Done |
| FR-033 | Filter papers by year | `ContentQuery.inYear` | same | Done |
| FR-034 | Preview papers | `ContentAccessService.open` | `aStudentOpensAPublishedFreeResource` | Done |
| FR-035 | Download free papers | `ContentAccessService.download`; `QuestionPaper` is always free | `freeQuestionPapersCanBeDownloaded`, `theFreePaperNeverDependsOnBuyingTheGuide` | Done |
| FR-036 | Show subject, level, year, source | `ResourceSummary` | `aPaperSummaryShowsYearAndSource` | Done |
| FR-037 | Administrators upload and organise papers | `ContentAuthoringService.uploadQuestionPaper` | `ContentQueryServiceTest.QuestionPapersAndGuides`, `PremiumGuideJourneyTest` | Done |
| FR-038 | Verify status and distribution rights | `Resource.publish` requires confirmed rights | `publishingRequiresConfirmedDistributionRights` | Done |
| FR-039 | Link to the premium guide | `ContentQueryService.guidesFor` | `aPaperLinksToItsGuides`, `aGuideCanOnlyBeLinkedToAnExistingQuestionPaper` | Done |
| FR-040 | Keyword search for papers | `ContentQuery.matching` | `keywordSearchCoversEveryResourceType` | Done |

## 6.5 Premium guides

| FR | Requirement | Where | Tested by | Status |
|---|---|---|---|---|
| FR-041 | Premium-guide library | `ContentQuery.ofType(PREMIUM_GUIDE)` | `guidesShowTheirPriceBeforePurchase` | Done |
| FR-042 | Show title, subject, level, price before purchase | `ResourceSummary` | `guidesShowTheirPriceBeforePurchase` | Done |
| FR-043 | Preview selected portions | `PremiumGuide` preview file, `ContentAccessService.preview` | `aGuidePreviewNeedsNoPurchase` | Done |
| FR-044 | Buy an individual guide | commerce `PurchaseService.initiatePurchase` | `aStudentStartsAPurchaseAtTheDisplayedPrice`, `aStudentBuysTheGuideForAPaper` | Done |
| FR-045 | Verify payment before access | `PurchaseService.verify` via `PaymentGateway` | `aVerifiedPaymentCompletesThePurchaseAndGrantsAccess`, `startingAPurchaseNeverGrantsAccessByItself` | Done |
| FR-046 | Purchased guides in the library | learning `LibraryService.purchased` | `purchasedGuidesAppearInTheLibrary` | Done |
| FR-047 | Access previously purchased guides | entitlements survive archiving (A-18) | `purchasedContentStaysAvailableAfterArchiving`, `withdrawingAGuideKeepsItForBuyersAndTellsThem` | Done |
| FR-048 | Prevent unauthorised premium access | `ContentAccessService` checks `EntitlementQueries` | `premiumContentNeedsAnEntitlement` | Done |
| FR-049 | Administrators set and update prices | `PublicationService.setPrice` | `onlyAdministratorsSetPrices`, `aLaterPriceChangeDoesNotChangeAStartedPurchase` | Done |
| FR-050 | Record purchase date and transaction reference | `Purchase` | `aNewPurchaseIsInitiatedAndRecordsWhatWasBoughtAndWhen`, `recordingTheTransactionReferenceMakesThePaymentPending` | Done |
| FR-051 | Administrators correct guides | `ContentAuthoringService.updateDetails` (audited `CORRECT`) | `administratorsCanCorrectAPublishedResource` | Done |
| FR-052 | Students report guide errors | support `SupportService.submit` (GUIDE_ERROR); `POST /api/support/requests`; Report an Error on Premium Guide Details, Help and Support, Feedback Management | `aStudentReportsAnErrorInAGuide`, `aGuideErrorMustNameThePremiumGuide` | Done |

## 6.6 Search and discovery

| FR | Requirement | Where | Tested by | Status |
|---|---|---|---|---|
| FR-053 | Global search | `ContentQueryService.search(ContentQuery.everything().matching(…))` | `keywordSearchCoversEveryResourceType` | Done |
| FR-054 | Return lessons, notes, papers, guides | same | same | Done |
| FR-055 | Filter results by subject and level | `ContentQuery` | `searchResultsCanBeFilteredBySubjectAndLevel` | Done |
| FR-056 | Topic-based filtering | `ContentQuery.onTopic` | `lessonsAreFilteredByTopic` | Done |
| FR-057 | Recently added and featured | `recentlyAdded`, `featured`, `PublicationService.setFeatured` | `recentlyAddedResourcesComeNewestFirst`, `featuredResourcesAreListed` | Done |
| FR-058 | Recommendations by subjects and level | `ContentQueryService.recommendedFor`, optionally of one kind (SRS 8.1) | `recommendationsMatchTheStudentsLevelAndSubjects`, `recommendationsCanBeNarrowedToOneKind` | Done |

## 6.7 Learning progress

| FR | Requirement | Where | Tested by | Status |
|---|---|---|---|---|
| FR-059 | Record lessons viewed | `ResourceAccessed` event → `ProgressService.recordAccess` | `openingByAStudentIsAnnounced`, `openingAResourceRecordsIt` | Done |
| FR-060 | Recently accessed resources | `ProgressService.recentlyAccessed` | `recentResourcesAreNewestFirstAndListedOnce` | Done |
| FR-061 | Lesson-completion indicators | `ProgressService.markCompleted`, `RecentItem.completed` | `ProgressServiceTest.Completion` | Done |
| FR-062 | Personal learning dashboard | `DashboardService` | `theDashboardShowsRecentSavedAndPurchasedResources` | Done |
| FR-063 | Save resources for later | `LibraryService` | `LibraryServiceTest` | Done |

## 6.8 Payments and premium access

| FR | Requirement | Where | Tested by | Status |
|---|---|---|---|---|
| FR-064 | Show prices before purchase | `ResourceSummary.price`; the price is fixed when the purchase starts | `guidesShowTheirPriceBeforePurchase`, `aStudentStartsAPurchaseAtTheDisplayedPrice` | Done |
| FR-065 | Approved payment mechanisms | `PaymentMethod`, `PaymentGateway` port | `FakePaymentGateway` in all commerce tests | Done (real providers pending, see assumptions) |
| FR-066 | Verify payment before premium access | same as FR-045 | `aPendingPaymentGrantsNothingUntilTheProviderConfirmsIt` | Done |
| FR-067 | Purchase confirmation | `PurchaseCompleted` → `NotificationEventHandlers.onPurchaseCompleted` | `aCompletedPurchaseIsConfirmed`, `aCompletedPurchaseIsConfirmedToTheBuyer` | Done |
| FR-068 | Transaction history | `PurchaseService.history`, `TransactionAdminService.allTransactions` | `studentsSeeTheirOwnPurchasesNewestFirst`, `administratorsSeeEveryTransactionNewestFirst` | Done |
| FR-069 | Failed, cancelled, pending transactions | `PaymentStatus` (A-21) | `aDeclinedPaymentIsRecordedAsFailedAndGrantsNothing`, `aPaymentTheProviderCancelledIsRecordedAsCancelled`, `aPendingPayment…` | Done |
| FR-070 | No duplicate grants for one transaction | `EntitlementService.grantForPurchase` (idempotent); one purchase per transaction reference; in PostgreSQL a unique `transaction_reference` and entitlements keyed by purchase | `oneTransactionCannotPayForTwoPurchases`, `checkingACompletedPurchaseAgainGrantsAndConfirmsNothingTwice`, `grantingTwiceForTheSamePurchaseCreatesOnlyOneEntitlement`, `aTransactionReferencePaysForOnePurchaseOnly` | Done |
| FR-071 | Report payment problems | `SupportService.submit` (PAYMENT_PROBLEM); `POST /api/support/requests`; Help and Support, Support Requests | `aStudentReportsAPaymentProblem`, `aStuckPaymentIsReportedAndCorrectedByAnAdministrator`, `SupportApiTest`, `support.test.js` | Done |
| FR-072 | Refunds or corrections | `TransactionAdminService.refund`; `PurchaseService.refreshStatus` by an administrator | `aRefundRemovesAccessAndIsAudited`, `anAdministratorCanRecheckAStudentsPaymentWithTheProvider` | Done |

## Other SRS sections covered

| SRS | What | Where | Tested by |
|---|---|---|---|
| 6.9 | Notifications: new content, announcements, purchase and security, purchased-resource changes, promotional control | notifications | `NotificationEventHandlersTest`, `NotificationServiceTest` |
| 6.10 | Lifecycle Draft → Submitted → Approved → Published → Archived; administrative management | content `Resource`, `PublicationService` | `LessonTest`, `PublicationServiceTest` |
| 7.2 | Never grant access just because a payment started | `PurchaseService` | `startingAPurchaseNeverGrantsAccessByItself` |
| 7.3 | Password hashing, role checks, sessions, server-side entitlement checks, payment validation on the server, audit | accounts, content, commerce, `AuditTrail` | `Pbkdf2PasswordHasherTest`, `reviewAndPublicationStepsAreAudited`, `aTransactionTheProviderDoesNotKnowIsTreatedAsFailed` |
| 7.3 | Recover purchase entitlements (and all other data) after application restarts | PostgreSQL, one schema per module: `Storage.postgres`, the `Jdbc…` adapters, `DatabaseMigrations` | `PlatformRestartTest.aPurchasedGuideStillOpensAfterARestart`, `DatabaseApiTest`, the `Postgres…StorageTest` classes |
| 7.3 | A failed request leaves no half-saved change (a completed purchase always has its entitlement) | `@Transactional` controllers | `DatabaseApiTest.aRequestThatFailsPartWayKeepsNoneOfItsChanges`, `ArchitectureTest.everyControllerRunsEachRequestInOneTransaction` |
| 7.7 | Maintainability: modular, layered, tested | the whole structure | `ArchitectureTest`, `DependencyStabilityTest` |
| 10.3 | Purchases kept separate from entitlements | commerce and entitlements modules | `aRefundRemovesAccessAndIsAudited` |
| 12.1 | Successful purchase, end to end | all modules | `PremiumGuideJourneyTest.aStudentBuysTheGuideForAPaper` |
| 12.2 | Failed purchase and retry, end to end | all modules | `PremiumGuideJourneyTest.aFailedPaymentGrantsNothingAndTheStudentCanRetry` |
| 14.2 | Content upload process, end to end | all modules | `LessonJourneyTest.aTeacherUploadsALessonThatStudentsLearnFrom` |
| 16.1 | Distribution rights confirmed before publishing | `Resource.confirmDistributionRights` | `publishingRequiresConfirmedDistributionRights` |

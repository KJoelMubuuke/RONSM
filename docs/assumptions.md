# Assumptions

The SRS says *what* the platform must do. In some places code cannot work without a more exact
decision: a minimum password length, the order of payment statuses, who may edit a draft. Each such
decision is listed here, so it is never hidden in the code.

Rules for this list:

- Every entry is the **smallest decision** that lets the code work, and points to the SRS text it fills in.
- The code and tests mention the ID (for example `// A-21`), so `grep -rn "A-21"` finds every place it applies.
- To change a decision: change the test first, watch it fail, then change the code (see [TDD.md](TDD.md)).

Each table has these columns:

- **ID**: the number to search for.
- **Decision**: what the code does.
- **Why / SRS**: the SRS text it fills in.
- **Checked by**: the test that pins the decision.

## Curriculum

| ID | Decision | Why / SRS | Checked by |
|---|---|---|---|
| A-01 | The first release serves one curriculum: Uganda (UNEB). It is seeded with levels S1–S6 and the subjects Mathematics, Physics, Chemistry and Biology. | SRS 2.1, 5.1, 5.2 and the closing "key decision" ask for one curriculum at launch. | `AccountJourneyTest.theCurriculumIsSeeded…` |
| A-02 | Education-level codes are unique, ignoring case. | Needed so "S4" means one level (SRS 5.1). | `CurriculumServiceTest.EducationLevels` |
| A-03 | Subject names are unique, ignoring case. | Avoids two "Physics" subjects (SRS 5.2). | `CurriculumServiceTest.Subjects` |
| A-04 | Topic names are unique within their subject but may repeat across subjects. | SRS 5.3: topics sit under a subject. | `topicNamesAreUniqueWithinASubjectOnly` |
| A-05 | S1–S4 are lower secondary; S5–S6 are upper secondary. | SRS 5.1 supports both stages but does not map the levels. This mapping follows Uganda's O-level and A-level split. | `AccountJourneyTest` |
| A-06 | Names are stored without surrounding spaces. | Keeps "Physics " and "Physics" from being different. | `SubjectTest` |

## Accounts

| ID | Decision | Why / SRS | Checked by |
|---|---|---|---|
| A-07 | Passwords need at least 8 characters. | SRS 7.3 asks for secure passwords. 8 is the NIST SP 800-63B minimum. | `PasswordPolicyTest` |
| A-08 | Phone numbers use international E.164 form: `+` followed by 8–15 digits. Spaces and dashes are ignored. | FR-001 "supported phone number". | `ContactIdentifierTest` |
| A-09 | A session expires after a configurable lifetime, 30 days by default. | SRS 7.3 "secure session/token management". | `AuthenticationServiceTest.sessionsExpire` |
| A-10 | A password-reset code works once and expires, 1 hour by default. Asking for a reset for an unknown contact sends nothing and returns no error. | FR-003. Without the silence rule, the reset form would reveal who has an account. | `AuthenticationServiceTest.PasswordReset` |
| A-11 | Requesting deletion signs the student out everywhere at once. The account is erased automatically 30 days later; signing in before then cancels the deletion, and a forgotten password can still be reset to do so. The web app says what is lost before asking. (Until December 2026 an administrator erased accounts by hand.) | FR-008. SRS 16.3 leaves retention open; the grace period guards against a mistaken or someone else's request. | `ProfileServiceTest.AccountDeletion`, `AccountRetentionTest.DeletionRequests` |
| A-12 | Self-registration always creates a student. Administrators give other roles. The first administrator is created once, at setup. | FR-009, SRS 4. | `selfRegisteredAccountsAreStudents`, `onlyOneFirstAdministratorCanBeCreated` |
| A-13 | Email addresses are compared in lower case. Each email address or phone number has one account. | FR-001. | `aContactCanOnlyBeRegisteredOnce`, `aContactBelongsToOneAccountOnly` (PostgreSQL, even when sign-ups race) |

## Content

| ID | Decision | Why / SRS | Checked by |
|---|---|---|---|
| A-14 | Documents are PDF, PNG or JPEG. | FR-022 and FR-023 name PDF, "images" and "other approved formats". | `DocumentFormat` |
| A-15 | A resource description is optional; a missing one is stored as empty. | SRS 14.2 step 28 asks for one, but nothing depends on it. | `ResourceDetails` |
| A-16 | A creator may edit only their own resources, and only while they are drafts. Administrators may correct any resource that is not archived, and each correction is audited. | SRS 4.2, 4.3, FR-051. | `creatorsEditOnlyTheirOwnDrafts`, `administratorsCanCorrectAPublishedResource` |
| A-17 | Archived resources are read-only. | SRS 6.10 lifecycle ends at Archived. | `archivedResourcesCannotBeEdited` |
| A-18 | A student who bought a resource keeps access after it is archived. Nobody else can open it. | FR-047 "previously purchased guides subject to published terms". | `purchasedContentStaysAvailableAfterArchiving`, `withdrawingAGuideKeepsItForBuyersAndTellsThem` |
| A-19 | To students, unpublished resources look like they do not exist ("not found"), so drafts do not leak. | SRS 6.10: only published content is offered. | `unpublishedResourcesAreInvisibleToStudents` |

## Entitlements and commerce

| ID | Decision | Why / SRS | Checked by |
|---|---|---|---|
| A-20 | A refund revokes the access that its purchase granted. | FR-072. SRS 10.3 keeps purchases and entitlements separate. | `aRefundRemovesAccessAndIsAudited` |
| A-21 | Payment status transitions:<br>• INITIATED → PENDING or CANCELLED<br>• PENDING → COMPLETED, FAILED or CANCELLED<br>• COMPLETED → REFUNDED<br>FAILED, CANCELLED and REFUNDED are final. A retry is a new purchase. | SRS 12.3 lists the statuses and says the exact transitions depend on the provider. | `PaymentStatusTest` |
| A-22 | A payment is accepted only when the provider reports it completed, for exactly the price recorded when the purchase started. An unknown transaction or a different amount counts as failed. | FR-045, FR-066, SRS 7.3 "validate payment confirmations on the server", SRS 17.2. | `aPaymentForTheWrongAmountIsNotAccepted`, `aTransactionTheProviderDoesNotKnowIsTreatedAsFailed` |
| A-23 | One purchase buys one resource. Bundles come later. | SRS 11.4: "Begin with individual guide purchases". | `Purchase` holds one `ResourceRef` |
| A-24 | Only students buy, and free resources are never sold. | SRS 4.1, SRS 6.4. | `onlyStudentsBuyResources`, `freeResourcesAreNotSold` |
| A-25 | Starting a new purchase does three things with the student's earlier attempts at the same resource:<br>• an attempt that was never paid is cancelled;<br>• a pending payment is first checked with the provider;<br>• if that payment is still pending, the new purchase is refused. | SRS 12.2 step 14: "Check transaction status before retries that could cause duplicate charges". | `PurchaseServiceTest.Retrying` |
| A-26 | Recording a refund does not move money. The refund itself is made with the provider or app store, whose own policies apply. | FR-072 "under published policies and applicable rules". | `TransactionAdminService.refund` |
| A-27 | The sales report counts purchases completed in the period [from, to) that were not refunded, grouped by resource and currency. | SRS 4.3, 14.1 "sales reports". | `theSalesReportCountsCompletedPurchasesInThePeriod` |
| A-38 | Until a payment provider is chosen, a test provider stands in for it, and no money moves. It is switched on only by `PLATFORM_PAYMENTS_MODE=test`; unset, nothing can be paid. The student starts a test payment, which is pending, and says on Payment Processing how the provider answers (as the design's "Simulate" buttons do). The platform still asks the provider before granting anything, exactly as it will ask a real one. Test payments are kept in memory, so a restart forgets the pending ones (their purchases then fail when checked). | SRS 6.8, 15 and 20 item 57 leave the provider to be confirmed; SRS 7.3, 17.2: confirmations are verified on the server. | `FakePaymentGatewayTest`, `PaymentModeTest`, `PaymentApiTest` |

## Learning

| ID | Decision | Why / SRS | Checked by |
|---|---|---|---|
| A-28 | Lesson position and completion are saved only for a lesson the student has opened. Opening is where Content checks access. | Keeps the premium check in one place (FR-048). | `aLessonMustBeOpenedBeforeProgressIsSaved` |
| A-29 | Saved lists show only resources that are still published. Purchased resources stay in the library (A-18). | FR-063, FR-046. | `aSavedResourceThatIsWithdrawnLeavesTheList` |
| A-30 | The dashboard shows the five most recently accessed resources. | SRS 6.7: "a simple dashboard". | `theDashboardShowsAtMostFiveRecentResources` |
| A-31 | A lesson is marked completed by the student or by the player at the end. Once recorded, a completion is kept. | FR-061 does not say how completion is detected. | `completionIsRecordedOnceAtTheFirstTime` |

## Support

| ID | Decision | Why / SRS | Checked by |
|---|---|---|---|
| A-32 | Support requests have four categories: GUIDE_ERROR (must name a premium guide), PAYMENT_PROBLEM, FEEDBACK and GENERAL. A request stays open until an administrator resolves it with a note. The optional support-staff role (SRS 4.4) is not modelled yet, so administrators handle requests. | FR-052, FR-071, SRS 4.3. | `SupportRequestTest`, `SupportServiceTest` |

## Notifications

| ID | Decision | Why / SRS | Checked by |
|---|---|---|---|
| A-33 | New-content alerts are the only optional (promotional) notifications. They are off until the user turns them on (opt-in, as app-store rules expect for promotional push). Announcements, purchase confirmations, security alerts and purchased-resource changes are always sent. | SRS 6.9: "Users should be able to control optional promotional notifications". | `newContentIsAnnouncedOnlyToUsersWhoAskedForIt`, `newContentAlertsAreOffUntilTheUserTurnsThemOn` |
| A-34 | Announcements go to every registered user. Notifications learns about users from the `UserRegistered` event. | SRS 6.9 "platform announcements". | `anAnnouncementReachesEveryRegisteredUser` |
| A-35 | Content is for signed-in users: browsing, searching and opening all need a session. | The SRS does not mention browsing without an account; every use case already acts for a signed-in `Actor` (FR-009), and premium checks need to know who is asking. | `ContentCatalogueApiTest.contentIsForSignedInUsers` |
| A-36 | The curriculum (education levels, subjects and topics) can be read without signing in; only administrators change it. | SRS 5 makes it the structure that all content is filed under. Reading it says nothing about any user, and the use cases that read it need no `Actor`. Changes follow FR-027 and SRS 6.10. | `CurriculumApiTest.Reading`, `onlyAdministratorsChangeTheCurriculum` |
| A-37 | Files go between the browser and Cloudflare R2 (S3-compatible) through signed links, never through the API server. Lesson videos are MP4 and transcripts WebVTT, the formats every browser plays; documents are PDF, PNG or JPEG (A-14). An upload link lasts 1 hour, a link to watch or read 3 hours, a download link 15 minutes. | SRS 9.3 (files are not stored in the database), 14.2 ("validate ... supported file formats"), 15 (cloud storage). The SRS names no formats for videos or transcripts, nor how long links last. | `FileStorageServiceTest`, `S3FileStorageTest` |
| A-39 | Copies kept for offline use (SRS 7.6, 13) live in the browser's IndexedDB on the student's device, never on the server. Lessons stay online only. A premium copy is checked against the student's purchases each time My Downloads is opened with a connection; if the purchase has ended (refunded), the copy is deleted from the device. Offline, copies stay until the next check. A service worker keeps the pages, scripts and styles a student opened (network first), so My Downloads opens without a connection; API answers are never kept. A copy whose file could not be fetched is kept as failed, so it can be retried. | SRS 13.3 asks for entitlement checks on premium copies, retrying failed downloads, sizes and identifying online-only content, and accepts that copying cannot be fully prevented. The SRS does not say when the check runs or what happens to a copy whose access ended. | `downloads.test.js`, `offline-store.test.js`, `service-worker.test.js` |
| A-40 | A signed-in user changes their password by giving the current one; the new one follows the password policy (A-07). Every session of the account ends, the one used too, so they sign in again, and the change is announced like a reset (SRS 6.9). A wrong current password is a 400, not a 401, so the screen can say so without signing the user out. | SRS 7.3 and 16.3 ask for secure accounts but do not describe changing a password; FR-003 covers only a forgotten one. | `AuthenticationServiceTest.PasswordChange`, `AuthenticationApiTest` |
| A-41 | A sales report is asked for by days, the first and last both included, and the days are UTC days like every time the API gives. Without a choice the screens show the last 30 days. The audit log names staff by their contact, or by id once the account is erased. | SRS 4.3 and 14.1 ask for sales reports and an audit log but say nothing of periods or time zones. | `PlatformAdminApiTest`, `platform.test.js` |
| A-42 | Administrators may turn off review for premium guides in Platform Settings. With review off, a premium guide that is submitted is approved at once (audited as `APPROVE_WITHOUT_REVIEW`); rights and a price are still needed to publish it. Review is on until someone turns it off, and other content always goes to review. Question papers stay free: the SRS fixes it, so the setting is shown, not offered. Two-step sign-in for staff, in the design, is not built and is not shown. | The owner asked on 2026-12-14 for settings administrators can edit. SRS 6.10 and FR-019 ask for review before publication. | `PublicationServiceTest.administratorsMayLetPremiumGuidesSkipReview`, `PlatformAdminApiTest`, `platform-screens.test.js` |
| A-43 | Real payments are MTN and Airtel Mobile Money in Uganda through Flutterwave's v3 API, switched on by `PLATFORM_PAYMENTS_MODE=flutterwave` with `PLATFORM_FLUTTERWAVE_SECRET_KEY` and `PLATFORM_WEB_URL`. The student gives their number and network; the network is guessed from the number (076–078 MTN, 070/074/075 Airtel). Flutterwave may show a short page of its own before the PIN prompt, then sends the student back to Payment Processing, which asks Flutterwave every 5 seconds for about 3 minutes. A guide is granted only when Flutterwave says the payment succeeded for the recorded price. A payment Flutterwave has not registered stays pending for 30 minutes before it counts as never made; an outage never fails one. Flutterwave needs an email for its receipt: the student's contact, or the first administrator's when the student signed up with a phone number. Each payment is asked of the provider that started it, so changing providers never strands one. Every provider implements `MobileMoneyProvider` and is listed once in `PaymentProviderCatalogue`, so adding one changes nothing else. | The owner chose Flutterwave on 2026-12-16 (SRS 20 item 57 leaves the provider open); SRS 6.8 names mobile money. | `FlutterwaveGatewayTest`, `MobileMoneyCheckoutTest`, `PaymentProvidersTest`, `PaymentModeTest`, `checkout.test.js`, `checkout-screens.test.js` |
| A-44 | Students may pay by card (Visa or Mastercard) when the payment provider switched on takes cards. The card is typed only on the provider's own secure page: RONSM never sees or stores a card number. `POST /api/card/checkouts` opens that page for a purchase made for `CARD` and sends the student back to Payment Processing, which asks the provider until it confirms. A provider takes cards by implementing `CardProvider` and listing `CARD` among its methods in `PaymentProviderCatalogue`; a provider may implement `MobileMoneyProvider`, `CardProvider` or both. Test mode offers both methods with no money moving. No provider that takes cards is switched on yet. | The owner asked for card payments on 2026-12-18. SRS 6.8 allows "other methods permitted by platform rules and applicable regulations". | `CardCheckoutTest`, `PaymentProvidersTest`, `PaymentModeTest`, `PaymentApiTest`, `checkout.test.js`, `checkout-screens.test.js` |
| A-45 | JJuma takes Mobile Money and cards, switched on by `PLATFORM_PAYMENTS_MODE=jjuma` with `PLATFORM_JJUMA_SECRET_KEY` and `PLATFORM_WEB_URL`, as its API is documented at doc.jjuma.com. Both open a payment with `POST /api/v1/payments/create` and send the student to JJuma's hosted page, where they finish paying; JJuma sends them back to Payment Processing, which asks `GET /api/v1/payments/verify/{transaction_id}` every 5 seconds. Only `successful` for the recorded price grants a guide; `failed`, `refunded` and `reversed` fail the purchase, `cancelled` cancels it, and `pending`, `flagged` or any other status keep it pending. JJuma looks payments up by its own `transaction_id`, so the purchase keeps that, after `JJUMA-`; the platform's own reference is sent as the idempotency key. A payment JJuma does not know fails; an outage never fails one. JJuma's webhooks are not used yet: the platform asks JJuma instead, which its documentation allows. Live payments need JJuma to verify the account and switch on live mode; Mobile Money in UGX and card collection must be enabled on the account. | The owner chose JJuma on 2026-12-18 because it accepts individuals with a National ID. | `JjumaGatewayTest`, `CardCheckoutTest`, `PaymentModeTest` |
| A-46 | The API's server also serves the web app's screens, at https://ronsm-api.onrender.com, and that is the address to share. On 2026-12-21 Airtel Uganda reset every connection to the two addresses `*.vercel.app` uses, so its students could not open the Vercel address at all, while Render was reachable. `PLATFORM_WEB_FILES` names the screens' folder and the container sets it; without it the server answers `/api` only. Payment providers send students back to `PLATFORM_WEB_URL`, now this address, because a sign-in is kept per address. A domain of the owner's own replaces it later. Since December 2026 the address to share is the platform's own domain, https://ronsm.org, which points to the same server. | NFR-001; the owner reported on 2026-12-21 that the site must open. | `WebAppHostingTest` |
| A-47 | Ten wrong passwords for one contact within 15 minutes pause sign-in for that contact, even with the right password, until the oldest of them is 15 minutes old. Signing in clears the count, attempts made while paused do not lengthen it, and sessions already open stay open. Contacts without an account are counted the same way, so the answer reveals nothing (FR-002). The count is per contact, not per network address, because a school's students often share one. | SRS 7.3: "rate-limit sensitive endpoints"; it gives no numbers. | `AuthenticationServiceTest.GuessingPasswords`, `AuthenticationApiTest`, `PostgresAccountsStorageTest.FailedSignIns` |
| A-49 | Password-reset codes are emailed through Brevo's web API (Render's free servers cannot open SMTP connections), from an address verified in Brevo, once `PLATFORM_EMAIL_API_KEY` and `PLATFORM_EMAIL_SENDER` are set. The email holds the code and a link to the reset page with the code filled in (`PLATFORM_WEB_URL`). One account is sent at most three codes an hour; further requests get the same answer and send nothing. The email leaves after the request is answered, so the answer takes as long whether or not the account exists, and a failing Brevo never breaks it. There is no SMS service yet, so an account with only a phone number cannot reset its password by itself. | FR-003, SRS 7.3 (rate-limit sensitive endpoints), SRS 15 (email or SMS service). The SRS names no provider or limits. | `AuthenticationServiceTest.PasswordReset`, `BrevoEmailSenderTest`, `EmailDeliveryTest` |
| A-50 | A student account not signed in to for two years (730 days) is erased. The student is sent a warning 30 days before, once, by email (an account with only a phone number gets no message until there is an SMS service); nobody is erased unless that warning went out at least 30 days earlier, and signing in restarts the two years. Staff accounts are never erased for being away. Erasing removes the account, its sessions and reset codes, and in every module the history, progress, saved items, notifications, support requests and access to paid guides. Purchase records stay, by account id only, as the payment record. The rules run every hour. | SRS 16.3 leaves retention open; Uganda's Data Protection and Privacy Act 2019 says personal data is kept no longer than needed. Two years covers a student away from the app for a whole school year or more. | `AccountRetentionTest.UnusedAccounts`, `PostgresErasureTest`, `AccountJourneyTest.anErasedAccountLeavesNothingOfTheStudentBehind` |
| A-51 | The Android app is a Trusted Web Activity: a small app that opens the live site (https://ronsm.org) full screen in the phone's browser engine, with no screens of its own. Every screen, fix and rule is shared with the web app and reaches the app at once; the app is about 1 MB and is built and signed on GitHub, so the developer's computer needs no Android tools. Android hides the browser bar only when the site names the app and its signing key in `/.well-known/assetlinks.json`. It needs Android 7 or later and Chrome or another browser that supports it; otherwise the site opens in a browser tab. An iPhone app is not built: on iPhone the site can be added to the home screen. | SRS names a mobile app on the same REST API; it does not require native screens. The owner asked for an app that takes little space. | `android.test.js`, `WebAppHostingTest.theSiteNamesItsAndroidApp` |

## Not decided yet (left open on purpose)

These are outside "domain + use cases" or need a business decision first:

- **Which payment providers**: SRS 6.8 and 20 item 57 say to confirm app-store billing rules first. The code has a `PaymentGateway` port; until a provider is chosen, the test provider of A-38 stands in for it.
- **Adaptive video streaming** (SRS 6.2: compression, adaptive streaming): R2 serves the MP4 as uploaded (A-37); a video service can replace it behind the same port.
- **Parent or guardian accounts**: SRS 4.4, optional.
- **Offline downloads on the device**: SRS 13. The backend says what *may* be downloaded; keeping files offline is the app's job.

# Screens and the SRS

Every screen of the Stitch design, the module it belongs to, the SRS requirements it serves, and whether it
talks to the REST API yet. **Live** screens call the API. **Design** screens show the approved layout under a
preview notice: their tables are empty and the sample people are gone, but cards (lessons, guides, papers) still
show the design's sample titles. Each becomes live when its module gets REST endpoints.
`test/architecture.test.js` checks that this list and the screens in `src/` match.

## Accounts (SRS 6.1)

| Screen | SRS | State |
|---|---|---|
| [StudentLogin](../src/accounts/pages/student-login/StudentLogin.html) | FR-002 | Live |
| [AdminLogin](../src/accounts/pages/admin-login/AdminLogin.html) | FR-002, FR-009 | Live |
| [StudentRegistration](../src/accounts/pages/student-registration/StudentRegistration.html) | FR-001, FR-004 | Live |
| [ForgotPassword](../src/accounts/pages/forgot-password/ForgotPassword.html) | FR-003 | Live |
| [ResetPassword](../src/accounts/pages/reset-password/ResetPassword.html) | FR-003 | Live |
| [MyAccount](../src/accounts/pages/my-account/MyAccount.html) | FR-004, FR-007, FR-008 | Live |
| [EditProfile](../src/accounts/pages/edit-profile/EditProfile.html) | FR-004, FR-005 | Live |
| [UserManagement](../src/accounts/pages/admin-users/UserManagement.html) | FR-008, FR-009 | Live: every user, deletion requests and role changes |
| [AdministratorProfile](../src/accounts/pages/admin-profile/AdministratorProfile.html) | FR-004, FR-007 | Live: sign out |
| [StudentProfileSetup](../src/accounts/pages/student-profile-setup/StudentProfileSetup.html) | FR-005, FR-006 | Live |
| [ChangePassword](../src/accounts/pages/change-password/ChangePassword.html) | 7.3, 16.3, A-40 | Live: needs the current password; every session ends |
| [UserDetails](../src/accounts/pages/admin-user-details/UserDetails.html) | FR-009, 14.1 | Live: who the user is, their status, and their role |

## Curriculum (SRS 5)

| Screen | SRS | State |
|---|---|---|
| [SubjectManagement](../src/curriculum/pages/admin-subjects/SubjectManagement.html) | 5.2, 14.1, FR-027 | Live |
| [TopicManagement](../src/curriculum/pages/admin-topics/TopicManagement.html) | 5.3, 14.1, FR-027 | Live |

## Content (SRS 6.2 to 6.5, 6.10)

| Screen | SRS | State |
|---|---|---|
| [LessonsCatalogue](../src/content/pages/lessons-catalogue/LessonsCatalogue.html) | FR-010, FR-011, FR-012, FR-020, 8.2 | Live |
| [SubjectLessons](../src/content/pages/subject-lessons/SubjectLessons.html) | FR-010, FR-011 | Live |
| [TopicLessons](../src/content/pages/topic-lessons/TopicLessons.html) | FR-011 | Live |
| [LessonDetails](../src/content/pages/lesson-details/LessonDetails.html) | FR-010, FR-011, FR-012, FR-013, FR-016, FR-020 | Live: details, the video player (FR-013) and Save for Later (FR-016) |
| [LessonTranscript](../src/content/pages/lesson-transcript/LessonTranscript.html) | FR-017, A-37 | Live: the WebVTT lines with their times, the file, back to the player |
| [MaterialsCatalogue](../src/content/pages/materials-catalogue/MaterialsCatalogue.html) | FR-021, FR-028, FR-029 | Live |
| [MaterialsBySubject](../src/content/pages/materials-subject/MaterialsBySubject.html) | FR-021 | Live |
| [MaterialDetails](../src/content/pages/material-details/MaterialDetails.html) | FR-022, FR-023, FR-024, FR-025, FR-029 | Live: details, opening in the page (FR-024) and download where allowed (FR-025). Save for Later (FR-026) |
| [DownloadableMaterials](../src/content/pages/downloadable-materials/DownloadableMaterials.html) | FR-025, 13.1, 13.3 | Live: downloadable materials with sizes, and Keep Offline |
| [QuestionPapersLibrary](../src/content/pages/question-papers-library/QuestionPapersLibrary.html) | FR-030 to FR-033, FR-039, FR-040, 8.3 | Live |
| [QuestionPapersBySubject](../src/content/pages/question-papers-subject/QuestionPapersBySubject.html) | FR-031, FR-032, FR-033 | Live |
| [QuestionPaperDetails](../src/content/pages/question-paper-details/QuestionPaperDetails.html) | FR-034, FR-035, FR-036, FR-039 | Live: details, guides, opening in the page (FR-034) and download where allowed (FR-035) |
| [PremiumGuidesCatalogue](../src/content/pages/premium-guides-catalogue/PremiumGuidesCatalogue.html) | FR-041, FR-042, 8.4 | Live |
| [PremiumGuidesBySubject](../src/content/pages/premium-guides-subject/PremiumGuidesBySubject.html) | FR-041 | Live |
| [PremiumGuideDetails](../src/content/pages/premium-guide-details/PremiumGuideDetails.html) | FR-039, FR-042, FR-043, FR-052 | Live: details, the paper it solves, opening once bought and the free sample (FR-043). Purchase (FR-044) waits for the payments phase |
| [LessonsManagement](../src/content/pages/admin-lessons/LessonsManagement.html) | FR-018, 4.2, 6.10, 14.1 | Live: every item of this kind in any status for administrators, each leading to its page (Review or View); a content creator sees their own work |
| [AddNewLesson](../src/content/pages/admin-add-lesson/AddNewLesson.html) | FR-012, FR-017, FR-018, FR-049, 9.3, 14.2, 16.1 | Live: uploads the video (its length read from the file) and an optional transcript, records the lesson and submits it for review; a premium lesson has no price, a lesson pass opens it (A-52) |
| [EditLesson](../src/content/pages/admin-edit-lesson/EditLesson.html) | FR-018, FR-051, 6.10, 14.2, 16.2 | Live (administrators): starts from the lesson as stored; saves the corrected details; a draft can be submitted for review once saved; archived lessons are read-only. The video stays as uploaded |
| [MaterialsManagement](../src/content/pages/admin-materials/MaterialsManagement.html) | FR-027, 4.2, 6.10, 14.1 | Live: every item of this kind in any status for administrators, each leading to its page (Review or View); a content creator sees their own work |
| [AddAcademicMaterial](../src/content/pages/admin-add-material/AddAcademicMaterial.html) | FR-027, FR-049, 9.3, 14.2, 16.1 | Live: uploads the file to storage, records the material, prices it if premium (administrators only) and submits it for review |
| [QuestionPapersManagement](../src/content/pages/admin-papers/QuestionPapersManagement.html) | FR-037, 4.2, 6.10, 14.1 | Live: every item of this kind in any status for administrators, each leading to its page (Review or View); a content creator sees their own work. Papers stay free |
| [AddQuestionPaper](../src/content/pages/admin-add-paper/AddQuestionPaper.html) | FR-030, FR-033, FR-037, FR-038, 9.3, 14.2, 16.1 | Live: uploads the paper, records its type, year, origin and attribution (always free) and submits it for review. Rights are confirmed at approval (FR-038) |
| [PremiumGuidesManagement](../src/content/pages/admin-guides/PremiumGuidesManagement.html) | FR-039, FR-051, 4.2, 6.10, 14.1 | Live: every item of this kind in any status for administrators, each leading to its page (Review or View); a content creator sees their own work. Each guide names the paper it solves and its price |
| [AddPremiumGuide](../src/content/pages/admin-add-guide/AddPremiumGuide.html) | FR-039, FR-043, FR-049, FR-051, 9.3, 14.2, 16.1 | Live: uploads the guide and an optional free sample, links a published paper, sets the price (administrators only) and submits it for review |
| [EditPremiumGuide](../src/content/pages/admin-edit-guide/EditPremiumGuide.html) | FR-039, FR-049, FR-051, 14.2, 16.2 | Live (administrators): as Edit Lesson, with the linked paper shown and the price to change. Content creators' own drafts wait for the API to return their origin |
| [ContentSubmissionReview](../src/content/pages/admin-review-queue/ContentSubmissionReview.html) | FR-019, 6.10, 14.1 | Live: what waits for review, and what is approved but not yet published, each leading to its review |
| [ContentApprovalDetails](../src/content/pages/admin-approval-details/ContentApprovalDetails.html) | FR-019, FR-038, FR-049, 6.10, 16.1, 16.2 | Live: the item, its origin, attribution and rights, its file, and the checklist (for guides the SRS 16.2 checks). A submission is approved and published, or sent back; an approved item is published. The checklist itself is not stored; the rights confirmation is |
| [ContentRejection](../src/content/pages/admin-request-changes/ContentRejection.html) | FR-019, 16.2 | Live: sends a submission back to its creator as a draft. The API keeps no written note, so the page asks for none; there is no separate rejection |
| [PublishedContent](../src/content/pages/admin-published/PublishedContent.html) | 4.3, 6.10, FR-047, FR-057 | Live: what students can find now. Each item is featured on the home screen or no longer, or archived after the administrator confirms; archiving cannot be undone, and buyers keep the item (A-18) |
| [ArchivedContent](../src/content/pages/admin-archived/ArchivedContent.html) | 4.3, 6.10, FR-047 | Live: what was archived, with the day it was archived, each leading to its page |

## Learning (SRS 6.7, 13)

| Screen | SRS | State |
|---|---|---|
| [StudentDashboard](../src/learning/pages/student-dashboard/StudentDashboard.html) | FR-005, FR-057 to FR-062, 8.1 | Live |
| [VideoLessonPlayer](../src/learning/pages/video-lesson-player/VideoLessonPlayer.html) | FR-013, FR-014, FR-015, FR-016, FR-061, FR-048, 8.2 | Live: plays from the saved place, keeps it (pause, every 30 s, leaving), speed, completes at the end, favourite button, related materials on the topic; a premium lesson without a running pass leads to the lesson passes (A-52) |
| [FavouriteLessons](../src/learning/pages/favourite-lessons/FavouriteLessons.html) | FR-016, FR-014, FR-061, FR-063 | Live: the saved lessons with how far each got, leading to the player; the heart removes one |
| [LearningProgress](../src/learning/pages/learning-progress/LearningProgress.html) | FR-059, FR-060, FR-061, FR-014, FR-063 | Live: lessons opened and completed, saved count, each lesson with how far it got (Resume, Watch, Watch Again) and the other resources opened |
| [MyLibrary](../src/learning/pages/my-library/MyLibrary.html) | FR-046, FR-047, FR-063, FR-026, 13.2 | Live: purchases (each guide with its paper, Open and Offline Copy) and saved materials (Open, Remove), counted in the tabs |
| [MyDownloads](../src/learning/pages/my-downloads/MyDownloads.html) | 7.6, 13.3, A-39 | Live: copies kept in this browser, sizes, retry, delete; premium copies checked against purchases |
| [DownloadDetails](../src/learning/pages/download-details/DownloadDetails.html) | 7.6, 13.1, 13.2, 13.3, A-39 | Live: open offline, keep, retry, delete; online-only resources say so |

## Commerce (SRS 6.8, 12)

| Screen | SRS | State |
|---|---|---|
| [PurchaseConfirmation](../src/commerce/pages/purchase-confirmation/PurchaseConfirmation.html) | FR-042, FR-044, FR-047, FR-064, FR-065, SRS 12.1 | Live: the item, its place and price, and the ways to pay that are switched on (the test provider until a real one is chosen, A-38). Proceeding buys and follows the payment. What the student already has, or is still paying for, is not offered again. The Buy button on premium material and guide pages leads here, and Get a lesson pass on premium lesson pages leads to a pass, with the other passes offered beside it (A-52) |
| [PaymentProcessing](../src/commerce/pages/payment-processing/PaymentProcessing.html) | FR-065, FR-066, SRS 12.2, 12.3 | Live: a pending payment with its item and reference. In test mode the student chooses how the test provider answers (A-38); with a real provider they check again (SRS 12.2 step 14). A payment that has ended goes to its outcome's page |
| [PaymentSuccessful](../src/commerce/pages/payment-successful/PaymentSuccessful.html) | FR-046, FR-066, FR-067, SRS 12.1 | Live: what was bought, the amount paid and the reference, with the way to open it. A payment that is not completed goes to its own page |
| [PaymentFailed](../src/commerce/pages/payment-failed/PaymentFailed.html) | FR-069, FR-071, SRS 12.2 | Live: says that nothing was granted, gives the reference to report if money left the student's account, and offers a retry, which settles the earlier attempts first (A-25) |
| [PaymentCancelled](../src/commerce/pages/payment-cancelled/PaymentCancelled.html) | FR-069, SRS 12.3 | Live: nothing was granted; leads back to the item's page |
| [PurchaseHistory](../src/commerce/pages/purchase-history/PurchaseHistory.html) | FR-050, FR-068 | Live: the student's purchases, newest first, with the day, the item (leading to it), the amount, the reference and the status. A pending payment leads to where it is followed |
| [PricingManagement](../src/commerce/pages/admin-pricing/PricingManagement.html) | FR-049, SRS 14.1 | Live (administrators): every premium guide in any status with its subject, class, current price and status; a guide that is not archived leads to Edit Premium Guide, where its price is changed |
| [TransactionManagement](../src/commerce/pages/admin-transactions/TransactionManagement.html) | FR-068, FR-069, SRS 12.3, 14.1 | Live (administrators): every transaction, newest first, with its reference, student, amount and status, filtered by status with a count for each; each leads to its details |
| [TransactionDetails](../src/commerce/pages/admin-transaction-details/TransactionDetails.html) | FR-050, FR-072, SRS 14.1, A-26 | Live (administrators): one transaction with its student, item, amount, way of paying, days and what the platform knows of the payment. A completed one can have a refund recorded after confirmation; a pending one can be checked again with the provider |
| [PurchasesManagement](../src/commerce/pages/admin-purchases/PurchasesManagement.html) | FR-046, FR-070, FR-072, SRS 14.1 | Live (administrators): what was bought, newest first, with the student, the item (leading to its transaction), the amount and whether its access is active or was removed by a refund |

## Support

| Screen | SRS | State |
|---|---|---|
| [HelpAndSupport](../src/support/pages/help-support/HelpAndSupport.html) | FR-052, FR-071 | Live: send a request, see your requests and their answers |
| [SupportRequests](../src/support/pages/admin-support/SupportRequests.html) | FR-071, FR-072, 14.1 | Live: open payment and general requests, resolved with a note |
| [FeedbackManagement](../src/support/pages/admin-feedback/FeedbackManagement.html) | FR-052, 14.1 | Live: open feedback and guide errors, resolved with a note |

## Notifications (SRS 6.9)

| Screen | SRS | State |
|---|---|---|
| [Notifications](../src/notifications/pages/notifications/Notifications.html) | 6.9 | Live: the inbox, newest first, each unread one marked read from here, and the opt-in for alerts about new content (off until the user turns it on) |

## Platform administration (SRS 14.1)

| Screen | SRS | State |
|---|---|---|
| [AdminOverview](../src/platform/pages/admin-overview/AdminOverview.html) | 14.1 | Live: registered students, what waits for review, and premium purchases and revenue over the last 30 days (A-41) |
| [AuditLog](../src/platform/pages/admin-audit-log/AuditLog.html) | 7.3, 17.2 | Live: every audited staff action, newest first, with the staff member, the record and the UTC time |
| [ReportsAndAnalytics](../src/platform/pages/admin-reports/ReportsAndAnalytics.html) | 4.3, 14.1 | Live: premium purchases and revenue per currency for a chosen period (the last 30 days at first), best sellers first (A-41) |
| [PlatformSettings](../src/platform/pages/admin-settings/PlatformSettings.html) | 14.1 | Live: administrators turn review of premium guides on or off, saved as they flip it (A-42); free question papers are shown as a fixed rule; the lesson pass prices are set here (A-52) |
| [PrivacyAndTerms](../src/platform/pages/privacy-terms/PrivacyAndTerms.html) | 7.8, 16.3 | Live: the approved privacy and licensing text; the owner should confirm the final legal wording |

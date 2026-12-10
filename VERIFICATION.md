# HireTrail verification

## Build and integration

The Maven wrapper completed `clean verify` with Java 21 and built the executable Spring Boot JAR. Five integration tests passed with the default H2 test configuration. The same suite passed with MySQL Community Server 8.4.13, using a separate database initialized from the included schema script.

The integration suite covers registration, duplicate emails, MVC login/logout, token issue and expiry, invalid signatures, separation of browser sessions and bearer authentication, application CRUD, normalized duplicate detection, pagination, date validation, skipped and repeated stages, historical rates, interview completion, knowledge bank searches, resume signature and ownership checks, referenced resume conflicts, follow-ups, profile preferences, cross-user access, CSV preview and atomic import, referrals and offers.

## Browser smoke run

Headless Chromium exercised the running JAR against MySQL 8.4.13 at 1440 × 1000 and 390 × 844. The run registered a fictional account and verified the zero dashboard, then created an application, moved it through recorded stages, scheduled and completed an interview, saved and searched a question, uploaded and downloaded a test PDF, mapped a resume to the application, and completed an overdue follow-up. It also previewed and confirmed a Quick Capture, triggered a duplicate warning, filtered the applications list, used the board view, checked analytics, updated the weekly goal, changed the time zone, saved a referral and an offer, imported selected CSV rows, and used mobile navigation. The run recorded no browser JavaScript errors.

## Coverage limits

Eclipse launch, Windows wrapper execution and browser engines other than Chromium remain unverified. Quick Capture covers common explicit recruitment phrases and date/time formats, with manual review for other wording. The included development setup uses Hibernate schema updates. Deployment-specific load testing and managed schema migrations are outside this handover.

# HireTrail

HireTrail is a private workspace for job seekers. Record applications, update stages, schedule interviews, save interview questions, link resume versions and review the results of your job search.

Live Demo : https://hiretrail-t6n7.onrender.com

->The application is hosted on Render's free tier.The initial request may take a minute or longer due to server cold starts.

Use Java 21, the included Maven 3.9.11 wrapper and MySQL 8. Spring Boot 3.5.16 runs the application with embedded Tomcat. The UI uses Thymeleaf, HTML, CSS, inline SVG and vanilla JavaScript. All fonts and UI assets ship with the project.

## Quick start

1. Install a **JDK** for Java 21 and confirm that both `java -version` and `javac -version` report 21. Set `JAVA_HOME` to the JDK directory.
2. Start MySQL 8. Run `database/01-create-database.sql` as a MySQL administrator. If you need a new local database account, edit the password placeholder in a private copy of `database/02-local-account.sql` and run it as an administrator. For example, run `mysql -u root -p < database/01-create-database.sql` from the project root.
3. Set the environment variables described below.
4. Run `./mvnw clean verify` and then `./mvnw spring-boot:run`. On Windows use `mvnw.cmd` in Command Prompt or `.\mvnw.cmd` in PowerShell.
5. Open <http://localhost:8082>, create your account and sign in.

You can also run the executable JAR after verification.

```bash
java -jar target/hiretrail-1.0.0.jar
```

### Configuration

| Variable | Default | Purpose |
| --- | --- | --- |
| `DB_URL` | `jdbc:mysql://localhost:3306/hiretrail_db` | JDBC URL for your MySQL 8 database |
| `DB_USER` | `hiretrail` | Database account |
| `DB_PASSWORD` | Empty | Password of the database account |
| `JWT_SECRET` | Required | Random secret of at least 32 UTF-8 bytes for HS256 |
| `UPLOAD_DIR` | `./uploads` | Writable directory for private PDF uploads |
| `SERVER_PORT` | `8082` | HTTP port |
| `DDL_AUTO` | `update` | Development schema setting. Use `validate` after applying the optional SQL schema. |
| `COOKIE_SECURE` | `false` | Set to `true` when the workspace is served over HTTPS. |

Example configuration for Bash or Zsh.

```bash
export DB_URL='jdbc:mysql://localhost:3306/hiretrail_db'
export DB_USER='hiretrail'
read -rsp 'MySQL password: ' DB_PASSWORD
export DB_PASSWORD
printf '\n'
export JWT_SECRET="$(openssl rand -hex 32)"
export UPLOAD_DIR="$PWD/uploads"
mkdir -p "$UPLOAD_DIR"
./mvnw spring-boot:run
```

In PowerShell, use `$env:DB_USER = 'hiretrail'` and the same syntax for the other variables. PowerShell 7 can generate a random JWT secret with `$env:JWT_SECRET = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))`. Keep your chosen JWT secret stable across restarts if you need already issued tokens to remain valid until expiry.

Hibernate creates or updates the development tables on startup. The alternative is to run `mysql -u hiretrail -p hiretrail_db < database/03-schema.sql` once against an empty database and configure `DDL_AUTO=validate`. The provided database scripts preserve existing rows. Use versioned migrations and back up both the database and the upload directory for long-lived deployments.

### Eclipse import

1. Extract the ZIP into a new directory. Open **File → Import → Maven → Existing Maven Projects** in Eclipse and select the directory that contains `pom.xml`.
2. Select the HireTrail project and click **Finish**. In **Preferences → Java → Installed JREs**, add and select JDK 21. Use **Maven → Update Project** if Eclipse needs to refresh dependencies.
3. Open **Run → Run Configurations**, create a **Java Application** configuration and set the main class to `com.hiretrail.HireTrailApplication`. Spring Tools users can select **Spring Boot App**.
4. On the **Environment** tab, set `DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET` and an optional absolute `UPLOAD_DIR`. On the **JRE** tab, select JDK 21. Run the configuration and visit <http://localhost:8082>.

## Using the workspace

- **Applications** tracks company, role, source, job description, notes, referral contact, compensation, linked resume and follow-up date. Search, filter, sort, paginate or switch to a board for the current result page. Confirm likely duplicates when you intend to save them.
- **Stage history** records the initial Applied stage and each real change. Moving straight to Technical interview leaves Assessment unrecorded. Returning to a previous stage adds a new history entry.
- **Interviews** shows chronological upcoming rounds, scheduled rounds that need review, and a monthly calendar. Rounds support rescheduling, cancellation, completion and interview feedback. Add questions after completion. The Knowledge bank searches recorded questions and counts explicitly tagged improvement topics within the current view.
- **Resumes** accepts a named PDF up to 5 MB and keeps the original filename as display metadata. Delete a resume after unlinking it from all applications. Files are stored under generated names outside the static directory.
- **Quick capture** previews values from pasted text. Review and edit the extracted fields, choose an application, and confirm what to save. Select the retention checkbox to store the text in the job description. If saving multiple changes stops partway through, the page indicates what happened and lets you retry the remaining steps.
- **Action center** groups follow-ups by due date, lists upcoming rounds, and surfaces active applications without a status change for 7, 15 or 30 elapsed days. Change your time zone or weekly target in Profile.
- **Referrals and offers** store contacts and offer terms locally. The offer page groups side-by-side comparisons by currency. It does not convert currencies or score offers.
- **CSV import** supports UTF-8 CSV with a header, quoted fields and up to 100 rows per batch. Import selected valid rows after reviewing duplicate warnings. The selected batch is saved in one transaction. Required headers are `company`, `role`, `source` and `applied_date`. Optional headers are `job_url`, `jd_text`, `location`, `expected_salary`, `notes`, `referral_name`, `referral_contact` and `follow_up_date`.

New accounts start empty. For optional fictional records, choose **Applications → Import CSV → Download example CSV** and preview that file. Change its applied dates if needed. The file is also at `src/main/resources/static/example-applications.csv`.

## Architecture

| Layer | Package and examples |
| --- | --- |
| Entry point | `HireTrailApplication.java` starts Spring Boot. |
| MVC | `controller.mvc.Pages` prepares models and returns logical Thymeleaf view names. |
| REST | `controller.rest.ApplicationApi`, `InterviewApi`, `WorkspaceApi`, `AuthApi` and `CareerApi` expose DTOs. |
| Service | `Applications` owns state transitions and cascading deletion. `Interviews`, `Insights`, `Resumes`, `QuickCapture`, `CareerRecords` and `CsvApplications` handle their workflows. |
| Persistence | `entity` maps the tables. `repository` contains Spring Data JPA interfaces and owner-scoped queries. |
| Security | `SecurityConfig` defines two ordered filter chains. `Accounts` loads principals with BCrypt password hashes. `TokenService` issues 30-minute JWTs. |
| Errors and validation | `dto.Inputs` defines constraints. `exception.ApiErrors` translates REST exceptions into JSON. MVC has friendly status views. |
| Presentation | `templates/layout.html` and `icons.html` are shared fragments. `static/js/core.js` provides same-origin API calls, forms and time zone helpers. |

**MVC request.** The browser sends the session cookie. Spring Security runs before the `DispatcherServlet`. `HandlerMapping` selects a method in `Pages`, and `HandlerAdapter` invokes it. The method calls a service, then returns `ModelAndView` with attributes such as `summary` and `upcomingInterviews`. The auto-configured Thymeleaf `ViewResolver` maps a name like `dashboard` using `classpath:/templates/` and `.html`. The rendered HTML contains the initial view model.

**REST request.** Vanilla JavaScript fetches a short-lived JWT through the CSRF-protected session route `POST /auth/token`. It keeps the token in memory and sends `Authorization: Bearer …` to `/api/**`. Spring Security validates the token, MVC selects a REST controller and the controller calls the same service layer. An HTTP message converter writes JSON from DTOs. The REST chain is stateless. MVC logout ends the session and clears the browser's in-memory token. An issued JWT remains valid until its expiry.

**Data relationships.** Users have many applications, resume versions and referrals. An application optionally references one of the owner's resumes and has many history entries, interview rounds and offers. An interview has many questions. Ownership for nested records follows the parent application. Application deletion removes history, offers, interviews and questions in one transaction. It preserves shared resume versions. Hibernate stores timestamp fields as UTC instants. The browser displays interview and history timestamps in the user's profile time zone. The browser rejects ambiguous or nonexistent local interview times during daylight-saving transitions so the user can choose an unambiguous time.

### Metrics

Applied-from, applied-to and source filters define the cohort. Current stage counts sum to total. Ever shortlisted counts distinct applications with an explicit Shortlisted history entry. Interviewed counts distinct applications with a completed round. Offers received counts applications with an Offer received or Accepted history entry. Historical outcomes overlap. Rates use the corresponding application, source or resume cohort as the denominator. An empty cohort displays 0%.

Upcoming interviews count future scheduled rounds across all applications. Average response time measures the interval from local applied-date midnight to the first recorded non-Applied status, omitting negative intervals. Rejection breakdowns use the recorded stage preceding the latest rejection for currently rejected applications. Improvements reflect user tags.

### Spring concepts in the code

| Concept | Source |
| --- | --- |
| `@SpringBootApplication` | `HireTrailApplication` |
| `@Controller`, `ModelAndView`, logical views | `controller/mvc/Pages.java` |
| `ViewResolver` prefix and suffix | `application.properties` and Thymeleaf auto-configuration |
| `@RestController`, `@RequestMapping`, `@RequestBody` | `controller/rest/ApplicationApi.java` and neighboring controllers |
| `@Valid`, Jakarta Bean Validation | `dto/Inputs.java` and REST request methods |
| `@Service`, `@Transactional`, atomic history updates | `service/Applications.java` |
| `@Entity`, `@ManyToOne`, `@OneToMany` | `entity/Application.java` and `entity/Interview.java` |
| `JpaRepository`, entity graphs, pessimistic locks | `repository/ApplicationRepository.java` and `InterviewRepository.java` |
| `@Configuration`, `@Bean`, ordered `SecurityFilterChain` | `config/SecurityConfig.java` |
| `@RestControllerAdvice`, API status and validation errors | `exception/ApiErrors.java` |
| `@SpringBootTest`, MockMvc and Spring Security test | `src/test/java/com/hiretrail/HireTrailIntegrationTest.java` |

## REST reference

Base URL is `http://localhost:8082`. Send JSON except for multipart PDF upload and the plain-text Quick Capture variant. Errors contain `status`, `message` and `fieldErrors`. Missing or inaccessible individual resources return 404. Conflicting operations such as saving an unconfirmed duplicate or deleting a linked resume return 409.

| Method and path | Use |
| --- | --- |
| POST `/api/auth/register` | Create an account with `name`, `email` and `password`. Returns 201. |
| POST `/api/auth/login` | Returns `{token, tokenType, expiresIn}`. |
| GET `/api/me`, PATCH `/api/me/preferences` | Read the user and update `name`, `timezone` or `weeklyGoal`. A goal of 0 clears it. |
| GET/POST `/api/applications` | List or create. List supports `q,status,source,from,to,metric,sort,page,size`. |
| GET/PUT/DELETE `/api/applications/{id}` | Get `{application,history,interviews}`, update fields or delete. |
| PATCH `/api/applications/{id}/status`, GET `/api/applications/{id}/history` | Record status with an optional note or read the ordered history. |
| PATCH `/api/applications/{id}/follow-up` | Send an ISO `date`, `completed`, or both. |
| GET/POST `/api/applications/{id}/interviews` | List or create rounds. |
| GET `/api/interviews`, GET `/api/interviews/upcoming` | List all owned rounds or only future scheduled rounds. |
| GET/PUT/PATCH/DELETE `/api/interviews/{id}` | Detail, full edit, state/time patch or delete. |
| GET/POST `/api/interviews/{id}/questions` | List or add questions for a round. |
| GET `/api/questions`, PUT/DELETE `/api/questions/{id}` | Search with `q`, `topic` or `interviewId`, or update/delete an entry. |
| GET/POST `/api/resumes`, GET `/api/resumes/{id}/download`, DELETE `/api/resumes/{id}` | List, upload, download or delete. Multipart fields are `file`, `label` and optional `versionDate`. |
| GET `/api/dashboard`, GET `/api/analytics` | Read metrics. Both support `from`, `to` and `source`. |
| GET `/api/action-center`, GET `/api/follow-ups` | Get actions or due and overdue follow-ups. |
| POST `/api/quick-capture/preview` | Preview `{"text":"…"}` or a `text/plain` body. |
| GET/POST `/api/referrals`, PUT/DELETE `/api/referrals/{id}` | List, add, edit or delete referrals. |
| GET `/api/offers`, GET/POST `/api/applications/{id}/offers`, PUT/DELETE `/api/offers/{id}` | List, add, edit or delete offers. |
| POST `/api/applications/import/preview` | Preview CSV using `{"text":"…"}`. |
| POST `/api/applications/import` | Import selected application forms using `{"rows":[…]}`. |

Dates use ISO `YYYY-MM-DD`. Interview timestamps are ISO-8601 instants, for example `2026-12-15T05:30:00Z`. Quick Capture returns an extracted local date and local time separately. The list returns `content`, `page` (zero-based), `size`, `totalElements` and `totalPages`. The default size is 20, maximum 100. Sort with `updated` or `applied`. Historical filters are `shortlisted`, `interviewed` and `offers`.

- Sources are `REFERRAL`, `LINKEDIN`, `COMPANY_WEBSITE`, `CAMPUS` and `OTHER`.
- Stages are `APPLIED`, `SHORTLISTED`, `ASSESSMENT`, `TECHNICAL_INTERVIEW`, `HR_INTERVIEW`, `OFFER_RECEIVED`, `ACCEPTED`, `REJECTED` and `WITHDRAWN`.
- Interview modes are `ONLINE`, `PHONE` and `IN_PERSON`. States are `SCHEDULED`, `COMPLETED` and `CANCELLED`.

Example request bodies to send after obtaining a bearer token.

```json
{"company":"Acme Workshop","role":"Java Developer","source":"REFERRAL","appliedDate":"2026-01-15"}
```

```json
{"status":"SHORTLISTED","note":"Recruitment email received"}
```

## Verification and troubleshooting

See [VERIFICATION.md](VERIFICATION.md) for the build, database and browser results. The default suite uses H2 so it can run before MySQL is configured. Run it against a **disposable MySQL 8 database** by setting `TEST_DB_URL`, `TEST_DB_USER` and `TEST_DB_PASSWORD`, then running `./mvnw clean verify`. That run creates test accounts and records, so keep the test schema separate from your own data.

- **Release version 21 not supported:** point `JAVA_HOME` or the Eclipse run configuration to a JDK 21 installation and check `./mvnw -version`.
- **Database access denied or connection refused:** verify the MySQL host, port, name and credentials. Ensure the configured account can access `hiretrail_db` and create/alter tables when running in development mode.
- **Missing application secret:** set `JWT_SECRET` before starting the application. Keep it out of project files and source control.
- **Port already in use:** stop your other application or set `SERVER_PORT` to a free local port.
- **Resume upload fails:** confirm the file is a PDF under 5 MB and verify that the process can write to `UPLOAD_DIR`. Store the upload directory outside public static assets.
- **Capture fields are missing:** parser coverage is intentionally limited to common wording and explicit dates/times. Fill missing or uncertain fields during review. The system has no access to mailboxes or external job listings.

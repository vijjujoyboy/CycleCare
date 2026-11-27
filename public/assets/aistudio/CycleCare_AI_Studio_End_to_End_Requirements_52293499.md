# CycleCare --- End-to-End Requirements for Google AI Studio

**Version:** 1.0\
**Date:** 21 November 2026\
**Product:** CycleCare (working name)\
**Market:** India initially\
**Audience:** Women across life stages\
**First release:** Android-first\
**MVP privacy model:** Local-only, offline-capable, no account, no
backend, no ads

------------------------------------------------------------------------

## 1. Instructions to Google AI Studio

Build a real, working, mobile-first women's health application named
**CycleCare** from this specification. Do not create only a landing page
or static prototype. Implement working navigation, forms, validation,
local persistence, cycle calculations, symptom and pain logging,
supported local reminders, and data-management flows.

### Non-negotiable rules

1.  MVP requires no account and no internet connection after
    installation.
2.  All personal health records remain on the user's device.
3.  Do not create a backend, cloud database, Firebase/Supabase
    integration, server API, remote sync or authentication server.
4.  No ads, advertising SDKs, analytics, tracking pixels or data
    brokers.
5.  Never send health information to Gemini, another LLM or an external
    API.
6.  No AI chatbot in MVP.
7.  Do not diagnose, prescribe or claim to prevent medical conditions.
8.  Period, ovulation and fertile-window dates are estimates. Never
    label any date "safe" for unprotected sex or market this app as
    contraception.
9.  Do not add medication dosage advice.
10. Include empty, loading, success, validation-error and failure
    states.
11. Do not fake unsupported features. Clearly explain platform
    limitations.
12. Do not claim encryption, backup, offline support or reminders work
    until implemented and tested.

### Platform guidance

Google AI Studio Build mode may produce a web application rather than a
native Android app. Therefore, first build an **installable Progressive
Web App (PWA)** optimized for Android Chrome. Keep the domain logic
portable so it can later be wrapped with Capacitor or ported to React
Native/Expo. Do not describe a PWA as a native APK.

**Recommended AI Studio stack** - React + TypeScript. - Responsive CSS
or Tailwind with reusable design tokens. - IndexedDB for local
structured data, using a maintained library such as Dexie. - Web Crypto
API for vetted authenticated encryption (AES-GCM). - PWA manifest,
service worker and offline app shell. - React Hook Form and Zod (or
equivalent) for form validation. - Vitest and React Testing Library;
Playwright for end-to-end tests if supported. - No backend and no
external network calls for health features.

**Security caveat:** PWA/browser storage is not equivalent to native
SQLCipher plus Android Keystore. Do not advertise absolute or
"military-grade" security. If native-level data protection is a launch
requirement, build a native Android version with encrypted
SQLite/SQLCipher and Android Keystore before public release.

Before coding, tell the user which requirements AI Studio can implement
directly and which require native Android work. Then implement one
milestone at a time.

------------------------------------------------------------------------

## 2. Product vision

CycleCare is a trusted digital women's health companion. It helps women
record menstrual cycles, understand cycle patterns, log symptoms and
pain, access safe comfort guidance, and maintain private health
information.

**Positioning:** "Understand your cycle. Track your wellbeing. Keep your
health information private."

### Product principles

-   Privacy by default; collect the minimum.
-   Local-first and offline-capable.
-   No advertisements or health-data monetization.
-   Calm, non-judgmental and inclusive language.
-   Clearly distinguish user-entered facts from app-generated estimates.
-   Evidence-informed education, not diagnosis.
-   User controls export, import and deletion.
-   No guilt, streak pressure or manipulative reminders.

------------------------------------------------------------------------

## 3. Audience and release scope

Long-term audience: women across life stages. MVP should focus on adult
menstrual tracking. Teen users require a separately designed
age-appropriate experience and legal/privacy review before release.

  -----------------------------------------------------------------------
  Release                             Modules
  ----------------------------------- -----------------------------------
  MVP                                 Onboarding, period tracking,
                                      calendar, cycle history, cautious
                                      predictions, symptom tracking, Pain
                                      Relief Assistant, local reminders,
                                      privacy/data controls

  V2                                  PCOS/PCOD symptom journal (not
                                      diagnosis), fertility observations,
                                      trying-to-conceive mode, wellness,
                                      medication journal, health records

  V3                                  Pregnancy mode,
                                      perimenopause/menopause, clinically
                                      reviewed education, possible AI
                                      education assistant after separate
                                      privacy review

  V4                                  Health Connect, wearables, optional
                                      end-to-end encrypted backup/sync,
                                      optional partner sharing
  -----------------------------------------------------------------------

Do not show nonfunctional buttons for future features.

------------------------------------------------------------------------

## 4. Navigation and visual design

Five bottom navigation destinations:

1.  **Home** --- cycle summary, next expected period, quick logging.
2.  **Calendar** --- recorded periods, predicted dates and symptom
    markers.
3.  **Wellness** --- symptom journal and Pain Relief Assistant.
4.  **Insights** --- cycle history, averages, variability and
    explanations.
5.  **My Health** --- profile, preferences, privacy, export/import and
    deletion.

Do not show an AI chat in MVP. "Insights" is local calculation and
education only.

### Visual direction

Premium, warm, calm and reassuring. Use warm ivory/off-white
backgrounds, deep plum or muted berry primary actions, soft lavender
secondary surfaces, muted coral for period markers, teal for neutral
wellness information, and dark charcoal text. Avoid a childish look or
making every screen pink. Use generous spacing, readable typography,
simple icons and clear hierarchy.

### UX requirements

-   Mobile-first Android layout, responsive to small and large screens.
-   Bottom navigation on mobile.
-   Accessible labels, screen-reader support, scalable text and
    sufficient contrast.
-   Never use colour alone to convey meaning.
-   All copy in localization-ready string resources.
-   English first; prepare for Telugu, Kannada, Tamil and Hindi.
-   No ads, sponsored cards, interstitials or promotional pop-ups.
-   Notifications must be discreet by default.

------------------------------------------------------------------------

## 5. Detailed functional requirements

### 5.1 Onboarding and local profile

Explain in plain language that MVP data is stored on this device, with
no account or cloud sync. Allow the user to start without entering cycle
details.

Optional fields: - Last menstrual period start date. - Typical cycle
length. - Typical period duration. - Cycle regularity: regular /
irregular / not sure. - Preferred language. - Reminder preferences.

Allow "I don't know" and skip. Do not require sexual activity, pregnancy
intention, diagnosis or exact date of birth for basic tracking. Ask
notification permission only when the user enables reminders.

**Acceptance:** onboarding can be completed with all health questions
skipped; no account is required; preferences persist locally and can be
edited.

### 5.2 Period tracking

Features: - Add period start date and optional end date. - Mark period
as ongoing. - Log daily flow: spotting, light, medium, heavy. -
Distinguish spotting from menstrual day 1. - Optional notes. - Edit and
delete entries. - View historical periods. - Handle
overlapping/conflicting entries with a correction flow. - Never convert
predicted periods into confirmed records automatically.

Rules: - Cycle day 1 is the first day of menstrual bleeding, not
spotting. - Cycle length is calendar days between consecutive period
start dates. - Only valid consecutive starts contribute to cycle
statistics. - Ongoing/incomplete records are not treated as completed
cycles. - Never invent missing dates.

**Acceptance:** create, view, edit and delete period records; mark
ongoing and complete; log flow per day; calendar updates; data persists
after app reload.

### 5.3 Calendar

Show monthly calendar with previous/next month controls. Distinguish: -
Solid marker: user-recorded period. - Dashed/outlined marker: predicted
period. - Separate symbol: symptom entry. - Separate symbol: estimated
fertile window.

Selecting a date opens details or allows a new entry. Include a text
legend and accessible date descriptions. Predicted dates must never look
like confirmed events.

### 5.4 Cycle statistics and predictions

Show average cycle length, average period duration, recent cycle
lengths, cycle variability/range, number of valid cycles used and last
recorded period.

Prediction requirements: - Use only available user-entered history. - If
insufficient history exists, show "Not enough information yet". -
Explain how many cycles informed the estimate. - Show uncertainty/range
rather than false precision. - Recalculate after historical edits. -
Track algorithm version internally. - Never call calendar-estimated
ovulation "confirmed". - Never display "safe days". - Never describe the
app as contraception.

A simple calendar ovulation estimate may use an approximate luteal-phase
assumption, but individual timing varies. Do not claim a precise fertile
window from sparse history. If history is irregular, show low confidence
or no estimate.

### 5.5 Symptom tracking

Initial categories: - Cramps, headache, bloating, nausea, breast
tenderness, back pain, fatigue. - Acne/skin changes and digestive
changes. - Mood changes, irritability and stress. - Sleep quality and
energy. - Optional vaginal symptom observations.

Each entry supports date/time, category, severity where relevant,
optional notes and tags. Allow multiple symptoms per date, editing,
deletion, history review and export. Free-text notes are optional and
stay local.

### 5.6 Pain Relief Assistant

**Assessment fields** - Pain intensity 1--10. - Location: lower abdomen,
lower back, thighs, pelvic area, multiple locations. - Type: cramping,
stabbing, dull ache, pressure, other. - Optional duration, associated
symptoms and notes.

**Comfort measure catalogue** 1. Heat therapy: warm pack/heating pad
over lower abdomen or back for about 15--20 minutes with a cloth
barrier. Avoid burns; do not sleep with an unsafe heating device. 2.
Gentle movement: comfortable walking or stretching; stop if pain
worsens. 3. Relaxation: simple breathing guidance. 4. Hydration: general
comfort advice, not a treatment claim. 5. Gentle massage: only if
comfortable; stop if pain increases. 6. Ginger information: optional
educational content; evidence is limited and it may not suit everyone.

**Remedy feedback** - Pain before. - Remedy used. - Start/end time. -
Pain after. - Feedback: much better / a little better / no change /
worse.

Use language such as "You reported lower pain after heat therapy in
these sessions", not "This remedy will cure cramps".

**Safety path** Before self-care suggestions, prioritize medical
guidance for sudden, severe or worsening pain, fainting, fever, very
heavy bleeding, or pelvic pain with possible pregnancy. Do not trap
users in a remedy flow. Do not diagnose endometriosis, PCOS, fibroids or
other conditions. Do not prescribe medication or dosage.

### 5.7 Local reminders

Types: expected period reminder, user-configured cycle check-in and
optional symptom check-in.

Requirements: - Opt-in only. - User sets time and lead time. -
Pause/disable. - Recalculate after cycle history changes. - Handle
denied/revoked permission. - Default lock-screen text is discreet,
e.g. "You have a reminder". - Never expose period, fertility, pregnancy
or symptom details on lock screen by default. - If PWA notifications
cannot be reliably scheduled, disclose the limitation; do not pretend
they were scheduled. Native Android can use a local notification
implementation later.

### 5.8 Insights

Show cycle statistics, recent history, variation, symptom history, pain
history and remedy feedback trends. Avoid causal claims. Say "You
recorded headaches on these dates", not "Your hormones caused
headaches".

### 5.9 Settings and data controls

Include language, theme, reminder settings, privacy explanation,
encrypted export, import and delete-all. App lock may only be shown if
implemented securely.

Delete-all must explain consequences and request confirmation. Remove
local records, encryption key material and app-managed temporary files
as far as the platform permits.

------------------------------------------------------------------------

## 6. Data model

Use IndexedDB in the PWA; a future native Android app should use
encrypted SQLite/SQLCipher.

### Entities

**AppProfile** - id, createdAt, preferredLanguage, timezone,
onboardingCompleted, optional ageBand

**PeriodEntry** - id, startDate (`YYYY-MM-DD`), endDate (`YYYY-MM-DD`,
nullable), status (`ongoing`/`completed`), createdAt, updatedAt

**PeriodDayLog** - id, periodEntryId, date (`YYYY-MM-DD`), flow
(`spotting`/`light`/`medium`/`heavy`), optional notes

**SymptomLog** - id, date (`YYYY-MM-DD`), recordedAt (UTC timestamp),
symptomCode, optional severity (1--10), optional notes

**PainLog** - id, date, recordedAt, intensity (1--10), location,
painType, optional durationMinutes, associatedSymptoms, optional notes

**RemedySession** - id, remedyCode, startedAt, completedAt, painBefore,
painAfter, feedback

**ReminderSetting** - id, reminderType, enabled, localTime, leadDays,
discreetNotification

**PredictionSnapshot** - id, generatedAt, algorithmVersion, sampleCount,
predictedPeriodStart, estimatedOvulationDate, estimatedFertileStart,
estimatedFertileEnd, confidenceLabel, explanationCode

### Data rules

-   Use UUIDs.
-   Menstrual calendar dates are date-only strings; never convert them
    through UTC.
-   Event timestamps are UTC instants.
-   Store IANA timezone separately.
-   Validate date ranges and relationships.
-   Never persist predictions as actual periods.
-   Version schema migrations.
-   Store only necessary data.
-   Avoid exact DOB if an age band meets the need.

------------------------------------------------------------------------

## 7. Architecture and folder structure

``` text
cyclecare/
├── README.md
├── PRODUCT_REQUIREMENTS.md
├── SECURITY_PRIVACY.md
├── package.json
├── public/
│   ├── manifest.webmanifest
│   ├── icons/
│   └── offline.html
├── src/
│   ├── app/                 # App shell, routes and navigation
│   ├── components/          # Shared UI components
│   ├── features/
│   │   ├── onboarding/
│   │   ├── period/
│   │   ├── calendar/
│   │   ├── predictions/
│   │   ├── symptoms/
│   │   ├── pain-relief/
│   │   ├── reminders/
│   │   ├── insights/
│   │   └── settings/
│   ├── domain/              # Pure business rules and calculations
│   ├── application/         # Use cases and repository interfaces
│   ├── infrastructure/
│   │   ├── database/
│   │   ├── repositories/
│   │   ├── security/
│   │   ├── backup/
│   │   └── notifications/
│   ├── localization/
│   ├── theme/
│   ├── hooks/
│   ├── utils/
│   └── types/
├── tests/
│   ├── unit/
│   ├── integration/
│   └── e2e/
└── docs/
```

Rules: - UI components must not contain cycle calculations. - Use cases
coordinate actions. - Domain logic is pure and independently testable. -
Repository layer hides IndexedDB. - Platform adapters handle
notifications, export and PWA installability. - Keep all user-facing
text in localization files.

------------------------------------------------------------------------

## 8. Internal application service contracts

There is **no HTTP API** in the MVP. Use typed internal services.

**Period** - `createPeriodEntry(input)` -
`updatePeriodEntry(id, patch)` - `deletePeriodEntry(id)` -
`listPeriodEntries(dateRange)` - `logPeriodDay(input)`

**Calendar/prediction** - `getCalendarMonth(month)` -
`calculateCycleInsights()` - `generatePredictions(referenceDate)`

**Symptoms/pain** - `createSymptomLog(input)` -
`listSymptomLogs(dateRange)` - `createPainLog(input)` -
`startRemedySession(input)` - `completeRemedySession(input)`

**Reminders** - `getReminderSettings()` -
`updateReminderSettings(input)` - `scheduleLocalReminders()` -
`cancelLocalReminders()`

**Data** - `exportEncryptedBackup()` - `validateBackup(file)` -
`importBackup(file)` - `deleteAllLocalData()`

Use typed errors: `VALIDATION_ERROR`, `CONFLICTING_PERIOD`,
`DATABASE_UNAVAILABLE`, `ENCRYPTION_KEY_UNAVAILABLE`, `BACKUP_INVALID`,
`BACKUP_VERSION_UNSUPPORTED`, `NOTIFICATION_PERMISSION_DENIED`.

Do not log sensitive record values or raw database errors.

------------------------------------------------------------------------

## 9. Privacy and security

### MVP privacy promise

No health-data backend, cloud database, advertising system or
behavioural analytics. Personal health records remain on the device.

### PWA security requirements

-   Use IndexedDB, not localStorage, for health records.
-   Encrypt sensitive local data using a vetted Web Crypto
    implementation and authenticated encryption such as AES-GCM.
-   Never invent cryptography or hardcode keys.
-   Avoid third-party scripts and unnecessary dependencies.
-   Use a strict Content Security Policy where deployment supports it.
-   No health information in URLs, browser history, logs, analytics or
    error reports.
-   Do not request location, contacts, microphone or camera permissions.
-   Warn that device compromise, screenshots, browser inspection or
    device loss can still expose information.
-   Do not silently upload or back up data.

### Backup

-   User-initiated only.
-   Encrypted export.
-   Use a vetted key derivation function and authenticated encryption;
    do not implement cryptography manually.
-   Validate the entire file before import.
-   Do not overwrite existing data until validation succeeds.
-   Explain passphrase-loss consequences.
-   Never export plaintext by default.

### Network policy

PWA installation and app-shell delivery may require initial hosting, but
health features must work offline and health records must never be
transmitted to the host or another service.

------------------------------------------------------------------------

## 10. Medical safety

CycleCare is a record-keeping and educational tool, not a diagnostic or
treatment service.

-   No diagnosis of PCOS, endometriosis, fibroids, infertility or other
    conditions.
-   No medication prescriptions or dosage recommendations.
-   No contraception-safe-day claims.
-   No guarantee of ovulation or fertility.
-   Predictions are estimates and communicate uncertainty.
-   Educational content must be reviewed by a qualified clinician before
    public launch.
-   Concerning symptoms direct users to appropriate medical care.
-   No AI emergency triage.
-   No alarmist or shaming language.

Final warning-sign wording and clinical content require qualified
clinical review.

------------------------------------------------------------------------

## 11. Integrations

### MVP

-   PWA installability and offline cache.
-   Device date/timezone.
-   Local notifications only where supported.
-   User-initiated file picker/share sheet for backup.

### Future only

-   Android Health Connect with granular permissions and clear data
    mapping.
-   Wearables.
-   Optional end-to-end encrypted backup.
-   Remote AI only after explicit consent, data minimization and a
    separate privacy review.

### Prohibited

-   Advertising SDKs.
-   Data brokers.
-   Cross-app tracking.
-   Behavioural analytics.
-   Remote health-data processing in MVP.

------------------------------------------------------------------------

## 12. Testing

### Unit tests

-   Cycle length and period duration.
-   Date-only handling.
-   Leap years, month/year boundaries.
-   Prediction sample thresholds.
-   Irregular cycle behaviour.
-   Overlap/conflict validation.
-   Pain warning-sign routing.
-   Backup validation.

### Integration tests

-   IndexedDB create/read/update/delete.
-   Persistence after reload.
-   Encryption/decryption and wrong-key handling.
-   Migration behaviour.
-   Backup round trip.
-   Failed import leaves existing data intact.
-   Delete-all removes app-managed records and key material.

### UI tests

-   Onboarding skip path.
-   Period add/edit/delete.
-   Calendar date selection.
-   Symptom logging.
-   Pain flow and safety warning.
-   Remedy timer/feedback.
-   Reminder settings.
-   Export/import/delete.
-   Empty and error states.

### End-to-end scenarios

1.  Fresh install → onboarding → add period → view calendar.
2.  Airplane mode → add symptom → reload → verify persistence.
3.  Log pain → select heat therapy → record post-session pain.
4.  Deny notifications → app remains usable.
5.  Export encrypted backup → clear test data → import → verify.
6.  Delete all data → verify empty state.
7.  Change device timezone → verify period dates remain correct.

Quality gates: typecheck, lint, unit tests, integration tests,
browser/PWA build, Android Chrome usability, accessibility smoke test
and no unintended network requests.

------------------------------------------------------------------------

## 13. Screen inventory and low-fidelity mockups

Build these functional screens: 1. Welcome/privacy. 2. Onboarding. 3.
Home dashboard. 4. Monthly calendar. 5. Add/edit period. 6. Date
details. 7. Symptom logging. 8. Pain assessment. 9. Comfort measures.
10. Remedy timer. 11. Remedy feedback. 12. Cycle insights/history. 13.
Reminder settings. 14. My Health/settings. 15. Export backup. 16. Import
backup. 17. Delete-all confirmation. 18. Privacy and safety information.

### Home dashboard

``` text
┌──────────────────────────────────┐
│ CycleCare                        │
│ Good morning                     │
│                                  │
│ ┌──────────────────────────────┐ │
│ │ Cycle day 12                 │ │
│ │ Follicular phase (estimate)  │ │
│ │                              │ │
│ │ Next period                  │ │
│ │ About 16 days                │ │
│ │ Prediction, not a guarantee  │ │
│ └──────────────────────────────┘ │
│                                  │
│ [ Log period ] [ Log symptoms ]  │
│                                  │
│ Fertility estimate               │
│ Possible fertile window          │
│ Dates are uncertain              │
│                                  │
│ [ Symptoms ] [ Pain ] [ Mood ]   │
│                                  │
│ Home Calendar Wellness Insights  │
└──────────────────────────────────┘
```

### Calendar

``` text
┌──────────────────────────────────┐
│ Calendar             < November >│
│                                  │
│ Mo Tu We Th Fr Sa Su             │
│                         1        │
│  2  3  4  5  6  7  8             │
│  9 10 11 12 13 14 15             │
│ 16 17 18 19 20 21 22             │
│ 23 24 25 26 27 28 29             │
│ 30                               │
│                                  │
│ ● Logged period  ○ Predicted     │
│ ◇ Symptoms      △ Fertility est. │
│                                  │
│ Selected date                    │
│ No entries                       │
│ [ Add entry ]                    │
└──────────────────────────────────┘
```

### Pain assessment

``` text
┌──────────────────────────────────┐
│ Pain relief                      │
│                                  │
│ How intense is the pain?         │
│             6 / 10               │
│ ─────────●────────────           │
│                                  │
│ Where?                           │
│ [ Lower abdomen ] [ Back ]       │
│ [ Thighs ] [ Pelvic area ]       │
│                                  │
│ What does it feel like?          │
│ [ Cramping ] [ Dull ache ]       │
│                                  │
│ [ Continue ]                     │
│                                  │
│ Sudden/severe pain, fainting,    │
│ fever or very heavy bleeding    │
│ may need urgent medical care.   │
└──────────────────────────────────┘
```

### Comfort measures

``` text
┌──────────────────────────────────┐
│ Comfort measures                 │
│                                  │
│ Heat therapy                     │
│ Warm pack with cloth barrier     │
│ for 15–20 minutes.               │
│ [ Start timer ]                  │
│                                  │
│ Gentle movement                  │
│ Comfortable stretching.          │
│ [ View instructions ]            │
│                                  │
│ Relaxation                       │
│ Guided breathing.                │
│ [ Start ]                        │
│                                  │
│ Stop if symptoms worsen.         │
└──────────────────────────────────┘
```

### Privacy and data

``` text
┌──────────────────────────────────┐
│ Privacy & data                   │
│                                  │
│ Health data storage              │
│ On this device                   │
│                                  │
│ [ Export encrypted backup ]      │
│ [ Import backup ]                │
│ [ Delete all health data ]       │
│                                  │
│ No cloud sync in this version.   │
└──────────────────────────────────┘
```

------------------------------------------------------------------------

## 14. Definition of done

MVP is complete only when: - User starts without account creation. -
Period records can be created, edited and deleted. - Calendar and
history work. - Predictions are cautious, transparent and tested. -
Symptoms and pain can be recorded. - Pain guidance includes safety
escalation. - Remedy feedback works. - Reminders work where platform
supports them, with honest permission handling. - Data persists after
reload and offline. - Encrypted export/import is implemented and tested,
or clearly unavailable until safe implementation. - Delete-all works. -
No ads, analytics, backend, cloud database or health-data network
requests. - No fake features are presented as complete. - Critical tests
pass. - Privacy and medical content are reviewed before public release.

------------------------------------------------------------------------

## 15. Implementation milestones

Build incrementally. Do not attempt the entire product in one
uncontrolled generation.

### Milestone 1 --- App shell and design system

Create responsive React + TypeScript app, navigation, screen shells,
theme, reusable components and localization structure. Use clearly
labelled sample data only for design previews. No backend.

### Milestone 2 --- Local data layer

Implement IndexedDB repository and vetted Web Crypto encryption. Verify
persistence after reload. Add failure handling and tests. Do not claim
native-level protection.

### Milestone 3 --- Period tracking and calendar

Implement period CRUD, flow logs, calendar and history. Add date
edge-case tests.

### Milestone 4 --- Predictions and insights

Implement deterministic calculation module, uncertainty rules and
explanatory UI. Test sparse and irregular cycles.

### Milestone 5 --- Symptoms and pain

Implement symptom logging, pain assessment, safety path, comfort
measures, timer and feedback. Add tests.

### Milestone 6 --- Reminders and data management

Implement supported local notifications, encrypted backup export/import
and delete-all. Test offline behaviour and recovery.

### Milestone 7 --- QA and Android readiness

Test on Android Chrome, verify PWA installation/offline cache,
accessibility, small screens, no unintended network requests and all
health copy. Produce a known-limitations report.

------------------------------------------------------------------------

## 16. First response required from the builder

Before coding, inspect this document and report:

1.  Architecture you will implement.
2.  Exact frontend and local-storage technologies.
3.  Which requirements Google AI Studio can implement directly.
4.  Which requirements need a native Android wrapper or additional
    native work.
5.  Security limitations of PWA storage/encryption.
6.  Milestone-by-milestone implementation plan.

Then begin **Milestone 1 only**. Do not add a backend, Firebase, Gemini
API, analytics or ads. Do not claim encryption, offline support,
reminders or backup work until implemented and tested.

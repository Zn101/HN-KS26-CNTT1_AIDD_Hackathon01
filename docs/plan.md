# Implementation Plan (ClinicQ)

Each step includes a concrete verification method.

## Step 1: Initialize Git Baseline & Documentation
- Initialize Git in `starter-kit/` and commit untouched starter-kit as commit #1.
- Create `docs/conventions.md`, `docs/spec.md`, and `docs/plan.md`.
- **Verification:** `git log --oneline` shows initial commit; `git status` confirms `.env` is ignored.

## Step 2: Implement Feature 4.1 (Search, Specialty Filter, Check-in)
- **Backend:**
  - Fix `AppointmentService.listAppointments` to trim `patient` filter, ignore blank strings, and match case-insensitively.
  - Add `specialty` query parameter to `GET /api/appointments` with `400` validation for invalid values.
  - Add `CheckInRequest` DTO and `POST /api/appointments/{id}/check-in` endpoint + `checkIn` service method enforcing all 400/404/409 rules and >15m late rejection.
- **Frontend:**
  - Update `appointmentsApi.js` with `specialty` filter param and `checkInAppointment(id, arrivalTime)`.
  - Update `App.jsx` with specialty filter dropdown, arrival time display, and inline check-in form for `BOOKED` appointments.
- **Verification:**
  - Reset DB with `init.sql`, start backend (`gradlew.bat bootRun`), run `curl` / `Invoke-RestMethod` tests for:
    - `patient=nguyen`, `patient=  Nguyen `, `patient=   `
    - `specialty=PEDIATRICS`, `specialty=INVALID` (400), combined `status` + `specialty` + `patient`
    - Check-in valid (early, exact +15m), invalid `arrivalTime` (400), non-existent ID (404), non-BOOKED (409), wrong date (409), >15m late (409).
  - Run `npm run build` in `frontend/` and verify UI in browser.
  - Commit progress.

## Step 3: Implement Feature 4.2 (Reschedule & History)
- *(To be detailed upon receiving 4.2 requirements)*
- **Verification:** API + UI tests on `init.sql` + `npm run build` + progress commit.

## Step 4: Implement Feature 4.3 (Complete Visit & Reports)
- *(To be detailed upon receiving 4.3 requirements)*
- **Verification:** API + UI tests on `init.sql` + `npm run build` + progress commit.

## Step 5: Final Integration, Evidence (`submission.md`), and Cleanliness Check
- Re-run `init.sql`, execute all real test cases for 4.1, 4.2, 4.3, record exact commands and outputs in `submission.md`.
- Record `git log --oneline`, `git diff --stat <first-commit> HEAD`, `git status`, and `npm run build` in `submission.md`.
- **Verification:** `git status` clean, no `.env`/`node_modules`/`build` tracked, `npm run build` passes.

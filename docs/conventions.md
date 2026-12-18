# Project Conventions (ClinicQ)

## 1. Naming & Language
- All new files, classes, methods, variables, database tables, and columns MUST use meaningful English names.
- Backend packages follow existing structure under `com.clinicq`:
  - `controller`: REST endpoints (`/api/...`)
  - `service`: business logic and validation
  - `repository`: Spring Data JPA repositories
  - `model`: JPA entities and enums
  - `dto`: request/response payloads
  - `exception`: `ApiException` and `GlobalExceptionHandler`
- Frontend API calls live in `clinicq-booking/frontend/src/api/appointmentsApi.js`; UI components live in `clinicq-booking/frontend/src/`.

## 2. System Date & Time Rules
- `TODAY` MUST be read from `CLINICQ_TODAY` in `.env` via `AppointmentService.getToday()` (default `2026-12-23`). Never hardcode `TODAY` or use `LocalDate.now()` for business rules.
- Dates use ISO format `YYYY-MM-DD` (`parseStrictDate`).
- Clock times use 24-hour format `HH:mm` (`parseClockTime`, `00:00`–`23:59`).
- Appointment slots last 30 minutes, start at `:00` or `:30`, within `08:00`–`11:30` (morning) or `13:30`–`16:30` (afternoon) (`parseSlotTime`).

## 3. Money & Rounding Rules
- All monetary values are integer VND (`int`).
- Rounding to the nearest 1,000 VND: remainder `>= 500` rounds up, `< 500` rounds down (e.g., `34,500 -> 35,000`; `32,250 -> 32,000`).

## 4. Error Handling & API Responses
- Errors MUST return JSON `{ "error": "<message>" }` via `ApiException` with HTTP status:
  - `400 Bad Request`: invalid or missing input parameters/format.
  - `404 Not Found`: target resource (appointment, doctor) does not exist.
  - `409 Conflict`: business rule or state transition violation.

## 5. Data Independence & Git Hygiene
- Never hardcode IDs, doctor names, patient names, dates, or fees from `init.sql`. All logic must work on any dataset with the same schema.
- Never commit `.env`, `node_modules/`, `build/`, `.gradle/`, or `dist/`.
- Verify changes with `gradlew test` / `gradlew bootRun` (backend) and `npm run build` (frontend).

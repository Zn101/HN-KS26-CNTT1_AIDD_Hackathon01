# Functional Specification (ClinicQ)

## Scope & Out-of-Scope
### Out of Scope (Phạm vi không làm)
- Authentication, user accounts, or role-based access control.
- Automated SMS/email/push notifications to patients or doctors.
- Accent-insensitive Vietnamese search (patient names in data are ASCII without diacritics).
- Automatic cancellation of appointments when a patient is more than 15 minutes late.
- Modifying `sample-agent.diff` or `CLINICQ_TODAY` value in `.env`.

---

## Feature 4.1: Patient Search Fix, Specialty Filter, and Check-in

### 1. Search & Filter (`GET /api/appointments`)
Query parameters (all optional, combinable with AND logic, ordered by `id ASC`):
- `status`: `BOOKED | CHECKED_IN | COMPLETED | CANCELLED`. Invalid non-empty value -> `400`.
- `specialty`: `GENERAL | PEDIATRICS | DERMATOLOGY` (matches `appointment.doctor.specialty`). Invalid non-empty value -> `400`.
- `patient`: case-insensitive substring match against `appointment.patientName` after `.trim()`.
  - Edge cases:
    - Leading/trailing spaces (e.g. `"  Nguyen  "`) are trimmed before matching.
    - Empty string `""` or whitespace-only `"   "` does NOT filter by patient name (returns all matching other filters).
    - Case variations (`nguyen`, `Nguyen`, `NGUYEN`) all match identically.

### 2. Check-in (`POST /api/appointments/{id}/check-in`)
Request body: `{ "arrivalTime": "HH:mm" }`
Transitions an appointment from `BOOKED` to `CHECKED_IN` and saves `arrivalTime`.

Validation & Edge Cases (in order):
1. `arrivalTime` missing, blank, or not valid `HH:mm` (00:00–23:59) -> `400 Bad Request`.
2. Appointment `{id}` not found -> `404 Not Found`.
3. Appointment `status != BOOKED` (e.g. `CHECKED_IN`, `COMPLETED`, `CANCELLED`) -> `409 Conflict`.
4. `appointmentDate != TODAY` (past or future date) -> `409 Conflict`.
5. Arrival time vs `startTime`:
   - Early (`arrivalTime < startTime`), on time (`arrivalTime == startTime`), or late up to 15 minutes (`arrivalTime <= startTime + 15m`, e.g. 09:00 -> 09:15) -> **Allowed** (`200 OK`, status becomes `CHECKED_IN`, `arrivalTime` saved).
   - **Late > 15 minutes (`arrivalTime > startTime + 15m`) — Decision for 4.1 & 4.3:** **Rejected with `409 Conflict`** (`"Cannot check in more than 15 minutes late"`). The appointment remains `BOOKED` (cannot check in, and therefore cannot be completed in 4.3).

### 3. Frontend (4.1)
- Add a specialty `<select>` dropdown in the filter bar alongside status and patient search.
- Add a `Check-in` action button on `BOOKED` appointments allowing the receptionist to enter `arrivalTime` (`HH:mm`) and submit, displaying success/error banners.

---

## Feature 4.2: Reschedule with Fee & History

### 1. Reschedule (`POST /api/appointments/{id}/reschedule`)
Request body: `{ "newDate": "YYYY-MM-DD", "newStartTime": "HH:mm" }`
Doctor and `consultationFee` remain unchanged.

Validation & Edge Cases:
1. Input format & slot validation (`400 Bad Request`):
   - `newDate` must be a valid `YYYY-MM-DD` date, strictly after `TODAY` and at most 14 days after `TODAY` (`TODAY + 1` to `TODAY + 14` inclusive).
   - `newStartTime` must be a valid 30-min clinic slot (`08:00`–`11:30`, `13:30`–`16:30`, `:00` or `:30`).
   - `(newDate, newStartTime)` must not be identical to current `(appointmentDate, startTime)`.
2. Resource lookup (`404 Not Found`):
   - Appointment `{id}` must exist.
3. State & business rules (`409 Conflict`):
   - `status` must be `BOOKED` (`CHECKED_IN`, `COMPLETED`, `CANCELLED` -> `409`).
   - Current `appointmentDate` must not be before `TODAY` (`appointmentDate < TODAY` -> `409`; `appointmentDate == TODAY` is allowed).
   - `rescheduleCount` must be `< 2` (max 2 reschedules; 3rd attempt -> `409`).
   - Doctor must not have another slot-holding appointment (`BOOKED`, `CHECKED_IN`, `COMPLETED`) at `(newDate, newStartTime)`. `CANCELLED` appointments do not block the slot.

### 2. Reschedule Fee Calculation
- `daysNotice = oldDate - TODAY` (in days).
- `daysNotice >= 3`: `0%` (0 VND).
- `daysNotice == 1` or `2`: `15%` of `consultationFee`.
- `daysNotice == 0`: `30%` of `consultationFee`.
- Rounded to nearest 1,000 VND (`>= 500` rounds up, `< 500` rounds down).

### 3. Persistence & Response
- Update `appointmentDate`, `startTime`, increment `rescheduleCount`, add `fee` to `rescheduleFee`.
- Insert a row into `reschedule_history` (`appointment_id`, `old_date`, `old_time`, `new_date`, `new_time`, `fee`, `rescheduled_date = TODAY`).
- Return `{ "appointment": ..., "fee": <int>, "history": [...] }`.
- `GET /api/appointments/{id}/reschedules` returns `{ "appointmentId": <id>, "history": [...] }` (`404` if appointment not found).

### 4. Frontend (4.2)
- Add `Đổi lịch` button on `BOOKED` appointments (inline form for `newDate` and `newStartTime`).
- Add `Lịch sử` button on appointments to view persisted reschedule history from MySQL.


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

---

## Feature 4.3: Complete Visit, Discount Code, Late >15m Decision, and Doctor Report

### 1. Decision on Late Arrival > 15 Minutes (Mục 4.1 & 4.3)
- **Câu hỏi:** Khi bệnh nhân đến trễ quá 15 phút so với `startTime` (VD lịch #12 hẹn `10:30`, đến lúc `10:50`), hệ thống có cho check-in không, lịch chuyển sang trạng thái nào, có tính phí không, và lễ tân làm gì tiếp?
- **Quyết định:**
  1. **Không cho check-in:** Hệ thống từ chối check-in và trả về `409 Conflict` (`"Cannot check in more than 15 minutes late"`).
  2. **Trạng thái lịch:** Giữ nguyên `BOOKED` (không chuyển sang `CHECKED_IN` và do đó cũng không thể hoàn tất khám ở mục 4.3).
  3. **Tính phí:** Không phát sinh phí check-in trễ.
  4. **Lễ tân làm gì tiếp:** Hướng dẫn bệnh nhân thực hiện **đổi lịch** sang khung giờ/ngày khác (theo quy tắc mục 4.2, có tính phí đổi lịch đúng ngày hẹn 30% nếu còn lượt đổi) hoặc đặt lịch mới.
- **Lý do:** Mỗi khung giờ khám chỉ dài 30 phút; đến trễ hơn nửa khung giờ sẽ làm dồn lịch các bệnh nhân sau, nên cần giữ nguyên hàng đợi và xử lý qua luồng đổi lịch có kiểm soát.
- **Ca kiểm chứng:** `POST /api/appointments/12/check-in` với `{ "arrivalTime": "10:50" }` (lịch #12 hẹn `2026-12-23` lúc `10:30`) -> trả về `409 Conflict` với `{"error":"Cannot check in more than 15 minutes late"}` và trạng thái lịch #12 vẫn là `BOOKED`.

### 2. Complete Appointment (`POST /api/appointments/{id}/complete`)
Request body: `{ "serviceFee": <integer >= 0, optional>, "discountCode": <string, optional> }`
Transitions a `CHECKED_IN` appointment to `COMPLETED` and computes billing.

Validation & Edge Cases:
1. `serviceFee`: optional; if omitted/`null` -> `0`. Must be a non-negative integer (`>= 0`). Negative, decimal, or non-numeric -> `400 Bad Request`.
2. `discountCode`: optional; if omitted/`null` or `""` -> no discount (`discountCode = null`, `discountAmount = 0`).
   - Only valid code is exact `"HEALTH10"` (case-sensitive, no auto-trimming). Any other non-empty string (e.g. `"health10"`, `"VIP50"`, `" HEALTH10"`) -> `400 Bad Request`.
3. Appointment `{id}` not found -> `404 Not Found`.
4. Appointment `status != CHECKED_IN` -> `409 Conflict`.

Billing Calculation:
- `discountAmount`: if `"HEALTH10"`, `min(50000, roundToThousand(10% * (consultationFee + serviceFee)))`; otherwise `0`. (`rescheduleFee` is NOT discounted.)
- `totalAmount = consultationFee + rescheduleFee + serviceFee - discountAmount`.
- Set `status = COMPLETED`, `completedDate = TODAY`.
- After `COMPLETED`, check-in or reschedule attempts return `409 Conflict`.

### 3. Doctor Report (`GET /api/reports/doctors?from=YYYY-MM-DD&to=YYYY-MM-DD`)
- Both `from` and `to` are required, valid `YYYY-MM-DD` dates, with `from <= to`. Missing, invalid format, or `from > to` -> `400 Bad Request`.
- Includes all doctors ordered by `id ASC` (doctors with no matching appointments have all counts/revenue = `0`; no ranking/sorting by revenue).
- Filters appointments with `from <= appointmentDate <= to` (inclusive):
  - `completedCount`: count of `COMPLETED` appointments.
  - `cancelledCount`: count of `CANCELLED` appointments.
  - `revenue`: sum of `totalAmount` of `COMPLETED` appointments.
  - `BOOKED` and `CHECKED_IN` appointments are excluded from all metrics.

### 4. Frontend (4.3)
- Add `Hoàn tất` button on `CHECKED_IN` appointments with inline inputs for `serviceFee` and `discountCode`.
- Display billing columns (`Phí DV`, `Giảm giá`, `Tổng thu`) in the appointments table.
- Add "Báo cáo theo bác sĩ" section with `from` and `to` date inputs and report table.



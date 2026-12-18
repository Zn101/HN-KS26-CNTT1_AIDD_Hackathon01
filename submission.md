# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 07
- **Họ và tên:** Nguyễn Thạc Hưng
- **Lớp:** HN-KS24-CNTT1
- **Link repository GitHub:** https://github.com/Zn101/HN-KS26-CNTT1_AIDD_Hackathon01
- **Hệ điều hành:** Windows
- **Phiên bản Java, Node.js:** Java 17.0.20.1 (Temurin), Node.js v24.19.0

---

## 1. Tài liệu chuẩn bị trước khi giao việc cho agent (mục 4.5)

Ghi đường dẫn các tệp quy ước dự án, đặc tả và kế hoạch trong repository (giảng viên chấm trực tiếp trên các tệp này). Ghi rõ tệp và mục chứa quyết định của bạn về trường hợp bệnh nhân đến trễ quá 15 phút (mục 4.3):

```text
- Quy ước dự án: docs/conventions.md
- Đặc tả nghiệp vụ (có trường hợp biên và phạm vi không làm): docs/spec.md
- Kế hoạch chia bước (mỗi bước có cách kiểm): docs/plan.md
- Quyết định trường hợp bệnh nhân đến trễ quá 15 phút: docs/spec.md -> mục "Feature 4.3" -> "1. Decision on Late Arrival > 15 Minutes (Mục 4.1 & 4.3)"
```

---

## 2. Bằng chứng chạy thật – mục 4.1 (Tìm tên, lọc chuyên khoa, check-in)

Ghi đầu vào và kết quả chạy thật: ca thành công và ca lỗi (VD: tìm `nguyen`, tìm có dấu cách, chuyên khoa sai, check-in trễ đúng 15 phút, check-in khác ngày hẹn, giờ đến sai, lịch không tồn tại).

```shell
# Chạy trên dữ liệu init.sql gốc (CLINICQ_TODAY=2026-12-23)
curl "http://localhost:8080/api/appointments?patient=nguyen"
curl "http://localhost:8080/api/appointments?patient=%20%20Nguyen%20%20"
curl "http://localhost:8080/api/appointments?patient=%20%20%20"
curl "http://localhost:8080/api/appointments?specialty=PEDIATRICS&status=BOOKED"
curl "http://localhost:8080/api/appointments?specialty=INVALID"

curl -X POST "http://localhost:8080/api/appointments/999/check-in" -H "Content-Type: application/json" -d '{"arrivalTime":"08:00"}'
curl -X POST "http://localhost:8080/api/appointments/1/check-in" -H "Content-Type: application/json" -d '{"arrivalTime":"8:00"}'
curl -X POST "http://localhost:8080/api/appointments/3/check-in" -H "Content-Type: application/json" -d '{"arrivalTime":"08:30"}'
curl -X POST "http://localhost:8080/api/appointments/4/check-in" -H "Content-Type: application/json" -d '{"arrivalTime":"09:00"}'
curl -X POST "http://localhost:8080/api/appointments/12/check-in" -H "Content-Type: application/json" -d '{"arrivalTime":"10:46"}'
curl -X POST "http://localhost:8080/api/appointments/1/check-in" -H "Content-Type: application/json" -d '{"arrivalTime":"07:55"}'
curl -X POST "http://localhost:8080/api/appointments/2/check-in" -H "Content-Type: application/json" -d '{"arrivalTime":"09:15"}'
```

```text
patient=nguyen -> ids: 1,8,19
patient='  Nguyen  ' -> ids: 1,8,19
patient='   ' -> count: 22 (không lọc)
specialty=PEDIATRICS&status=BOOKED -> 4:PEDIATRICS:BOOKED, 5:PEDIATRICS:BOOKED, 11:PEDIATRICS:BOOKED, 21:PEDIATRICS:BOOKED
specialty=INVALID -> 400 {"error":"Invalid specialty filter"}

id=999 -> 404 {"error":"Appointment not found"}
id=1 bad time ("8:00") -> 400 {"error":"arrivalTime must be a valid HH:mm time"}
id=3 already CHECKED_IN -> 409 {"error":"Only BOOKED appointments can be checked in"}
id=4 wrong date (2026-12-24) -> 409 {"error":"Can only check in on the appointment date"}
id=12 late > 15m (10:30 -> 10:46) -> 409 {"error":"Cannot check in more than 15 minutes late"}
id=1 early (08:00 -> 07:55) -> 200 {"appointment":{"id":1,"status":"CHECKED_IN","arrivalTime":"07:55",...}}
id=2 exact +15m (09:00 -> 09:15) -> 200 {"appointment":{"id":2,"status":"CHECKED_IN","arrivalTime":"09:15",...}}
```

---

## 3. Bằng chứng chạy thật – mục 4.2 (Đổi lịch và lịch sử)

Ghi các ca: báo trước từ 3 ngày, báo trước 1–2 ngày (có làm tròn), đổi đúng ngày hẹn, trùng khung giờ bác sĩ, đổi vào khung giờ của lịch đã huỷ, đổi lần 3, ngày hoặc giờ mới sai, lịch đã qua, xem lịch sử.

```shell
# Chạy trên dữ liệu init.sql gốc (CLINICQ_TODAY=2026-12-23)
curl -X POST "http://localhost:8080/api/appointments/999/reschedule" -H "Content-Type: application/json" -d '{"newDate":"2026-12-28","newStartTime":"08:00"}'
curl -X POST "http://localhost:8080/api/appointments/3/reschedule" -H "Content-Type: application/json" -d '{"newDate":"2026-12-28","newStartTime":"08:00"}'
curl -X POST "http://localhost:8080/api/appointments/10/reschedule" -H "Content-Type: application/json" -d '{"newDate":"2026-12-28","newStartTime":"08:00"}'
curl -X POST "http://localhost:8080/api/appointments/4/reschedule" -H "Content-Type: application/json" -d '{"newDate":"2027-01-07","newStartTime":"08:00"}'
curl -X POST "http://localhost:8080/api/appointments/4/reschedule" -H "Content-Type: application/json" -d '{"newDate":"2026-12-28","newStartTime":"12:00"}'
curl -X POST "http://localhost:8080/api/appointments/4/reschedule" -H "Content-Type: application/json" -d '{"newDate":"2026-12-24","newStartTime":"09:00"}'
curl -X POST "http://localhost:8080/api/appointments/8/reschedule" -H "Content-Type: application/json" -d '{"newDate":"2026-12-29","newStartTime":"15:00"}'
curl -X POST "http://localhost:8080/api/appointments/5/reschedule" -H "Content-Type: application/json" -d '{"newDate":"2026-12-24","newStartTime":"09:00"}'

curl -X POST "http://localhost:8080/api/appointments/6/reschedule" -H "Content-Type: application/json" -d '{"newDate":"2026-12-27","newStartTime":"14:00"}'
curl -X POST "http://localhost:8080/api/appointments/5/reschedule" -H "Content-Type: application/json" -d '{"newDate":"2026-12-30","newStartTime":"10:00"}'
curl -X POST "http://localhost:8080/api/appointments/4/reschedule" -H "Content-Type: application/json" -d '{"newDate":"2026-12-28","newStartTime":"09:00"}'
curl -X POST "http://localhost:8080/api/appointments/1/reschedule" -H "Content-Type: application/json" -d '{"newDate":"2026-12-28","newStartTime":"08:00"}'
curl "http://localhost:8080/api/appointments/4/reschedules"
```

```text
id=999 -> 404 {"error":"Appointment not found"}
id=3 CHECKED_IN -> 409 {"error":"Only BOOKED appointments can be rescheduled"}
id=10 past (2026-12-20) -> 409 {"error":"Cannot reschedule a past appointment"}
id=4 date > 14d (2027-01-07) -> 400 {"error":"newDate must be after today and within 14 days"}
id=4 invalid slot (12:00) -> 400 {"error":"newStartTime must be a slot at :00 or :30, 08:00-11:30 or 13:30-16:30"}
id=4 same date & time -> 400 {"error":"New date and time must be different from current appointment"}
id=8 3rd reschedule -> 409 {"error":"Maximum reschedule limit (2) reached"}
id=5 conflict with #4 (2026-12-24 09:00) -> 409 {"error":"Doctor already has an appointment in this slot"}

id=6 into cancelled #7 slot (12-25 -> 12-27 14:00, 15% of 250k = 37.5k -> 38k) -> 200 {"fee":38000,"appointment":{...,"rescheduleCount":1,"rescheduleFee":38000},"history":[{"id":1,"oldDate":"2026-12-25","oldTime":"14:00","newDate":"2026-12-27","newTime":"14:00","fee":38000,"rescheduledDate":"2026-12-23"}]}
id=5 >=3d notice (12-26 -> 12-30 10:00, 0%) -> 200 {"fee":0,"appointment":{...,"rescheduleCount":1,"rescheduleFee":0},"history":[{"id":2,...}]}
id=4 1d notice + rounding (12-24 -> 12-28 09:00, 15% of 230k = 34.5k -> 35k) -> 200 {"fee":35000,"appointment":{...,"rescheduleCount":1,"rescheduleFee":35000},"history":[{"id":3,...}]}
id=1 same-day 0d notice (12-23 -> 12-28 08:00, 30% of 150k = 45k) -> 200 {"fee":45000,"appointment":{...,"rescheduleCount":1,"rescheduleFee":45000},"history":[{"id":4,...}]}
GET /api/appointments/4/reschedules -> 200 {"appointmentId":4,"history":[{"id":3,"oldDate":"2026-12-24","oldTime":"09:00","newDate":"2026-12-28","newTime":"09:00","fee":35000,"rescheduledDate":"2026-12-23"}]}
```

---

## 4. Bằng chứng chạy thật – mục 4.3 (Hoàn tất khám và báo cáo)

Ghi các ca: hoàn tất không mã, mã giảm dưới trần, mã chạm trần, phí dịch vụ sai, mã sai, hoàn tất lịch chưa check-in, bệnh nhân đến trễ quá 15 phút (theo quyết định của bạn), báo cáo một khoảng ngày, báo cáo sai tham số.

```shell
# Chạy trên dữ liệu init.sql gốc (CLINICQ_TODAY=2026-12-23)
curl -X POST "http://localhost:8080/api/appointments/999/complete" -H "Content-Type: application/json" -d '{}'
curl -X POST "http://localhost:8080/api/appointments/11/complete" -H "Content-Type: application/json" -d '{}'
curl -X POST "http://localhost:8080/api/appointments/9/complete" -H "Content-Type: application/json" -d '{"serviceFee":-5000}'
curl -X POST "http://localhost:8080/api/appointments/9/complete" -H "Content-Type: application/json" -d '{"serviceFee":"abc"}'
curl -X POST "http://localhost:8080/api/appointments/9/complete" -H "Content-Type: application/json" -d '{"serviceFee":100000,"discountCode":"health10"}'
curl -X POST "http://localhost:8080/api/appointments/9/complete" -H "Content-Type: application/json" -d '{"serviceFee":100000,"discountCode":" HEALTH10"}'
curl "http://localhost:8080/api/reports/doctors?from=2026-12-20&to=2026-12-10"
curl "http://localhost:8080/api/reports/doctors?from=2026-12-01"

# Ca trễ quá 15 phút (từ chối check-in -> không hoàn tất được)
curl -X POST "http://localhost:8080/api/appointments/12/check-in" -H "Content-Type: application/json" -d '{"arrivalTime":"10:50"}'

# Ca thành công (check-in #1 rồi hoàn tất không mã; hoàn tất #9 dưới trần; hoàn tất #3 chạm trần)
curl -X POST "http://localhost:8080/api/appointments/1/check-in" -H "Content-Type: application/json" -d '{"arrivalTime":"07:55"}'
curl -X POST "http://localhost:8080/api/appointments/1/complete" -H "Content-Type: application/json" -d '{}'
curl -X POST "http://localhost:8080/api/appointments/9/complete" -H "Content-Type: application/json" -d '{"serviceFee":150000,"discountCode":"HEALTH10"}'
curl -X POST "http://localhost:8080/api/appointments/3/complete" -H "Content-Type: application/json" -d '{"serviceFee":400000,"discountCode":"HEALTH10"}'
curl "http://localhost:8080/api/reports/doctors?from=2026-12-01&to=2026-12-31"
```

```text
id=999 -> 404 {"error":"Appointment not found"}
id=11 BOOKED -> 409 {"error":"Only CHECKED_IN appointments can be completed"}
id=9 serviceFee=-5000 -> 400 {"error":"serviceFee must be >= 0"}
id=9 serviceFee="abc" -> 400 {"error":"serviceFee must be a non-negative integer"}
id=9 discountCode="health10" -> 400 {"error":"Invalid discountCode"}
id=9 discountCode=" HEALTH10" -> 400 {"error":"Invalid discountCode"}
report from>to -> 400 {"error":"from must be on or before to"}
report missing to -> 400 {"error":"to must be a valid YYYY-MM-DD date"}
id=12 late > 15m (10:50) -> 409 {"error":"Cannot check in more than 15 minutes late"}

id=1 complete no code -> 200 {"appointment":{"id":1,"status":"COMPLETED","serviceFee":0,"discountCode":null,"discountAmount":0,"totalAmount":150000,"completedDate":"2026-12-23",...}}
id=9 complete below cap (150k, HEALTH10) -> 200 {"appointment":{"id":9,"status":"COMPLETED","serviceFee":150000,"discountCode":"HEALTH10","discountAmount":34000,"totalAmount":301000,"completedDate":"2026-12-23",...}}
id=3 complete hit cap (400k, HEALTH10) -> 200 {"appointment":{"id":3,"status":"COMPLETED","serviceFee":400000,"discountCode":"HEALTH10","discountAmount":50000,"totalAmount":550000,"completedDate":"2026-12-23",...}}
report 2026-12-01..2026-12-31 -> 200 {"from":"2026-12-01","to":"2026-12-31","doctors":[{"doctorId":1,"doctorName":"Nguyen Thi Lan","specialty":"GENERAL","completedCount":1,"cancelledCount":1,"revenue":150000},{"doctorId":2,"doctorName":"Tran Van Hung","specialty":"GENERAL","completedCount":3,"cancelledCount":0,"revenue":760000},{"doctorId":3,"doctorName":"Le Minh Tuan","specialty":"PEDIATRICS","completedCount":2,"cancelledCount":1,"revenue":800000},{"doctorId":4,"doctorName":"Pham Thu Trang","specialty":"PEDIATRICS","completedCount":1,"cancelledCount":0,"revenue":580000},{"doctorId":5,"doctorName":"Hoang Duc Minh","specialty":"DERMATOLOGY","completedCount":1,"cancelledCount":1,"revenue":250000},{"doctorId":6,"doctorName":"Vo Ngoc Anh","specialty":"DERMATOLOGY","completedCount":1,"cancelledCount":0,"revenue":368000}]}
```

---

## 5. Phản biện mã agent – mục 4.4 (`sample-agent.diff`)

| STT | Đoạn mã lỗi | Hậu quả khi chạy thật (ví dụ bằng dữ liệu mẫu) | Cách sửa đúng |
|---|---|---|---|
| 1 | `if (appointment.getRescheduleCount() > MAX_RESCHEDULE_COUNT)` (`AppointmentService.java` dòng 354 trong diff, `MAX_RESCHEDULE_COUNT = 2`) | Cho phép đổi lịch lần thứ 3 thay vì chặn `409`. VD với dữ liệu mẫu: lịch `#8` (`Nguyen Thu Ha`) đã có `reschedule_count = 2`, điều kiện `2 > 2` trả về `false` nên vẫn đổi tiếp được lần 3. | Sửa thành `if (appointment.getRescheduleCount() >= MAX_RESCHEDULE_COUNT)` để trả `409` khi đã đổi đủ 2 lần. |
| 2 | `appointmentRepository.findByDoctorIdAndAppointmentDateAndStartTime(doctorId, newDate, newStartTime).stream().anyMatch(...)` (`AppointmentService.java` dòng 358–360 trong diff) | Tính cả lịch `CANCELLED` là đang giữ khung giờ. VD với dữ liệu mẫu: đổi lịch `#6` (bác sĩ 5) sang `2026-12-27 14:00` (trùng giờ lịch `#7` cùng bác sĩ 5 đã `CANCELLED`) bị từ chối `409` dù lẽ ra phải đổi được. | Dùng `hasConflict(doctorId, appointment.getId(), newDate, newStartTime)` để chỉ kiểm tra các trạng thái giữ khung giờ (`SLOT_HOLDING_STATUSES`: `BOOKED`, `CHECKED_IN`, `COMPLETED`). |
| 3 | `int fee = appointment.getConsultationFee() * percent / 100 / 1000 * 1000;` (`AppointmentService.java` dòng 367 trong diff) | Phép chia nguyên luôn cắt bỏ phần lẻ thay vì làm tròn lên khi phần lẻ `>= 500` đồng. VD với dữ liệu mẫu: đổi lịch `#4` (phí khám `230.000`, hẹn `2026-12-24`, báo trước 1 ngày, mức 15% = `34.500`) bị tính thành `34.000` thay vì `35.000`. | Cộng nửa đơn vị làm tròn trước khi chia: `int fee = (int) (((long) appointment.getConsultationFee() * percent + 50_000L) / 100_000L * 1000L);` |

---

## 6. Git, phạm vi sửa và build (mục 4.5)

Dán kết quả `git log --oneline`, `git diff --stat <commit đầu> HEAD`, `git status` và `npm run build` (trong `frontend/`). Ghi 1–2 câu nhận xét: có tệp nào bị sửa ngoài phạm vi không.

```text
$ git log --oneline
0bc382c feat(4.3): implement complete visit, discount code, and doctor report
fed1dc0 feat(4.2): implement appointment rescheduling with fee and history
741888d feat(4.1): fix patient search, add specialty filter and check-in
3a75fd0 chore: initial untouched starter-kit

$ git diff --stat 3a75fd0 HEAD
 .../clinicq/controller/AppointmentController.java  |  36 ++-
 .../com/clinicq/controller/ReportController.java   |  28 +++
 .../main/java/com/clinicq/dto/CheckInRequest.java  |  13 ++
 .../clinicq/dto/CompleteAppointmentRequest.java    |  22 ++
 .../java/com/clinicq/dto/DoctorReportItem.java     |  34 +++
 .../java/com/clinicq/dto/RescheduleRequest.java    |  22 ++
 .../java/com/clinicq/model/RescheduleHistory.java  |  64 +++++
 .../repository/RescheduleHistoryRepository.java    |   9 +
 .../com/clinicq/service/AppointmentService.java    | 225 +++++++++++++++++-
 clinicq-booking/frontend/src/App.jsx               | 260 ++++++++++++++++++++-
 .../frontend/src/api/appointmentsApi.js            |  44 +++-
 docs/conventions.md                                |  33 +++
 docs/plan.md                                       |  37 +++
 docs/spec.md                                       | 125 ++++++++++
 14 files changed, 944 insertions(+), 8 deletions(-)

$ git status
On branch main
nothing to commit, working tree clean

$ npm run build (clinicq-booking/frontend)
vite v5.4.21 building for production...
transforming...
✓ 32 modules transformed.
rendering chunks...
computing gzip size...
dist/index.html                   0.42 kB │ gzip:  0.29 kB
dist/assets/index-BuBmVFbr.css    0.97 kB │ gzip:  0.47 kB
dist/assets/index-Dj6i2Njj.js   153.53 kB │ gzip: 48.87 kB
✓ built in 399ms

Nhận xét phạm vi sửa: Không có tệp nào bị sửa ngoài phạm vi. Chỉ sửa mã nguồn backend/frontend cần thiết cho 4.1–4.3, bổ sung tài liệu trong docs/ và cập nhật submission.md; không sửa sample-agent.diff, init.sql, và không commit .env, node_modules/ hay thư mục build/.
```

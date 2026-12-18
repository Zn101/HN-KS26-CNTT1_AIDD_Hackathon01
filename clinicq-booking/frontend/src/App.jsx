import { useEffect, useState } from "react";
import {
  checkInAppointment,
  completeAppointment,
  createAppointment,
  fetchAppointments,
  fetchDoctorReport,
  fetchDoctors,
  fetchHealth,
  fetchRescheduleHistory,
  rescheduleAppointment,
} from "./api/appointmentsApi";

const SLOT_TIMES = [
  "08:00", "08:30", "09:00", "09:30", "10:00", "10:30", "11:00", "11:30",
  "13:30", "14:00", "14:30", "15:00", "15:30", "16:00", "16:30",
];

const INITIAL_FORM = {
  doctorId: "1",
  patientName: "",
  appointmentDate: "2026-12-28",
  startTime: "08:00",
};

const STATUS_LABELS = {
  BOOKED: "Đã đặt",
  CHECKED_IN: "Đã đến",
  COMPLETED: "Khám xong",
  CANCELLED: "Đã huỷ",
};

const SPECIALTY_LABELS = {
  GENERAL: "Đa khoa (GENERAL)",
  PEDIATRICS: "Nhi khoa (PEDIATRICS)",
  DERMATOLOGY: "Da liễu (DERMATOLOGY)",
};

const money = (value) => `${Number(value || 0).toLocaleString("vi-VN")} VND`;

export default function App() {
  const [today, setToday] = useState("...");
  const [doctors, setDoctors] = useState([]);
  const [appointments, setAppointments] = useState([]);
  const [form, setForm] = useState(INITIAL_FORM);
  const [filters, setFilters] = useState({ status: "", specialty: "", patient: "" });
  const [checkInTargetId, setCheckInTargetId] = useState(null);
  const [arrivalTimeInput, setArrivalTimeInput] = useState("");
  const [rescheduleTargetId, setRescheduleTargetId] = useState(null);
  const [rescheduleForm, setRescheduleForm] = useState({ newDate: "", newStartTime: "08:00" });
  const [completeTargetId, setCompleteTargetId] = useState(null);
  const [completeForm, setCompleteForm] = useState({ serviceFee: "0", discountCode: "" });
  const [reportRange, setReportRange] = useState({ from: "2026-12-01", to: "2026-12-31" });
  const [reportDoctors, setReportDoctors] = useState([]);
  const [historyView, setHistoryView] = useState(null);
  const [banner, setBanner] = useState(null);

  async function refreshList(nextFilters = filters) {
    try {
      const [healthData, listData] = await Promise.all([fetchHealth(), fetchAppointments(nextFilters)]);
      setToday(healthData.today);
      setAppointments(listData.appointments);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  useEffect(() => {
    refreshList();
    fetchDoctors()
      .then((data) => setDoctors(data.doctors))
      .catch((err) => setBanner({ type: "err", text: err.message }));
  }, []);

  async function handleCreate(event) {
    event.preventDefault();
    try {
      const data = await createAppointment({ ...form, doctorId: Number(form.doctorId) });
      setBanner({ type: "ok", text: `Đã đặt lịch #${data.appointment.id}` });
      setForm(INITIAL_FORM);
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function changeFilter(field, value) {
    const next = { ...filters, [field]: value };
    setFilters(next);
    refreshList(next);
  }

  function openCheckIn(appointment) {
    setRescheduleTargetId(null);
    setCheckInTargetId(appointment.id);
    setArrivalTimeInput(appointment.startTime || "");
  }

  async function handleCheckIn(id) {
    try {
      const data = await checkInAppointment(id, arrivalTimeInput.trim());
      setBanner({ type: "ok", text: `Đã check-in lịch #${data.appointment.id} lúc ${data.appointment.arrivalTime}` });
      setCheckInTargetId(null);
      setArrivalTimeInput("");
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function openReschedule(appointment) {
    setCheckInTargetId(null);
    setRescheduleTargetId(appointment.id);
    setRescheduleForm({
      newDate: appointment.appointmentDate || "",
      newStartTime: appointment.startTime || "08:00",
    });
  }

  async function handleReschedule(id) {
    try {
      const data = await rescheduleAppointment(id, rescheduleForm.newDate, rescheduleForm.newStartTime);
      setBanner({
        type: "ok",
        text: `Đã đổi lịch #${data.appointment.id} sang ${data.appointment.appointmentDate} ${data.appointment.startTime} (phí lần này: ${money(data.fee)})`,
      });
      setRescheduleTargetId(null);
      setHistoryView({ appointmentId: id, history: data.history || [] });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleViewHistory(id) {
    try {
      const data = await fetchRescheduleHistory(id);
      setHistoryView({ appointmentId: id, history: data.history || [] });
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function openComplete(appointment) {
    setCheckInTargetId(null);
    setRescheduleTargetId(null);
    setCompleteTargetId(appointment.id);
    setCompleteForm({ serviceFee: "0", discountCode: "" });
  }

  async function handleComplete(id) {
    try {
      const rawFee = completeForm.serviceFee;
      const parsedFee = rawFee === "" ? 0 : (/^-?\d+$/.test(rawFee) ? Number(rawFee) : rawFee);
      const data = await completeAppointment(id, parsedFee, completeForm.discountCode);
      setBanner({
        type: "ok",
        text: `Đã hoàn tất lịch #${data.appointment.id} · Tổng thu: ${money(data.appointment.totalAmount)}`,
      });
      setCompleteTargetId(null);
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleLoadReport(event) {
    event.preventDefault();
    try {
      const data = await fetchDoctorReport(reportRange.from, reportRange.to);
      setReportDoctors(data.doctors || []);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  return (
    <div>
      <h1>ClinicQ</h1>
      <div className="meta">Quản lý lịch khám phòng khám · Ngày hệ thống: {today}</div>

      {banner && <div className={`banner ${banner.type}`}>{banner.text}</div>}

      <div className="card">
        <h3>Đặt lịch khám</h3>
        <form className="form-grid" onSubmit={handleCreate}>
          <select value={form.doctorId} onChange={(e) => setForm({ ...form, doctorId: e.target.value })}>
            {doctors.map((doctor) => (
              <option key={doctor.id} value={doctor.id}>
                {doctor.name} - {doctor.specialty} ({money(doctor.consultationFee)})
              </option>
            ))}
          </select>
          <input
            placeholder="Tên bệnh nhân"
            value={form.patientName}
            onChange={(e) => setForm({ ...form, patientName: e.target.value })}
          />
          <span />
          <label>
            Ngày hẹn{" "}
            <input type="date" value={form.appointmentDate} onChange={(e) => setForm({ ...form, appointmentDate: e.target.value })} />
          </label>
          <label>
            Giờ{" "}
            <select value={form.startTime} onChange={(e) => setForm({ ...form, startTime: e.target.value })}>
              {SLOT_TIMES.map((time) => (
                <option key={time} value={time}>{time}</option>
              ))}
            </select>
          </label>
          <button type="submit">Đặt lịch</button>
        </form>
      </div>

      <div className="card">
        <div className="filter-row">
          <select value={filters.status} onChange={(e) => changeFilter("status", e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            {Object.entries(STATUS_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
          <select value={filters.specialty} onChange={(e) => changeFilter("specialty", e.target.value)}>
            <option value="">Tất cả chuyên khoa</option>
            {Object.entries(SPECIALTY_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
          <input
            placeholder="Tìm tên bệnh nhân"
            value={filters.patient}
            onChange={(e) => changeFilter("patient", e.target.value)}
          />
        </div>
        <table>
          <thead>
            <tr>
              <th>ID</th><th>Bác sĩ</th><th>Chuyên khoa</th><th>Bệnh nhân</th><th>Ngày hẹn</th><th>Giờ</th><th>Giờ đến</th><th>Phí khám</th><th>Đổi lịch</th><th>Tổng thu</th><th>Trạng thái</th><th>Thao tác</th>
            </tr>
          </thead>
          <tbody>
            {appointments.map((appointment) => (
              <tr key={appointment.id}>
                <td>{appointment.id}</td>
                <td>{appointment.doctor?.name}</td>
                <td>{appointment.doctor?.specialty}</td>
                <td>{appointment.patientName}</td>
                <td>{appointment.appointmentDate}</td>
                <td>{appointment.startTime}</td>
                <td>{appointment.arrivalTime || "-"}</td>
                <td>{money(appointment.consultationFee)}</td>
                <td>{appointment.rescheduleCount > 0 ? `${appointment.rescheduleCount} lần (${money(appointment.rescheduleFee)})` : "0"}</td>
                <td>{appointment.status === "COMPLETED" ? money(appointment.totalAmount) : "-"}</td>
                <td>{STATUS_LABELS[appointment.status] || appointment.status}</td>
                <td>
                  <div style={{ display: "flex", flexWrap: "wrap", gap: "4px", alignItems: "center" }}>
                    {appointment.status === "BOOKED" && (
                      checkInTargetId === appointment.id ? (
                        <span style={{ display: "inline-flex", gap: "4px", alignItems: "center" }}>
                          <input
                            style={{ width: "70px" }}
                            placeholder="HH:mm"
                            value={arrivalTimeInput}
                            onChange={(e) => setArrivalTimeInput(e.target.value)}
                          />
                          <button type="button" onClick={() => handleCheckIn(appointment.id)}>Xác nhận</button>
                          <button type="button" onClick={() => setCheckInTargetId(null)}>Huỷ</button>
                        </span>
                      ) : (
                        <button type="button" onClick={() => openCheckIn(appointment)}>Check-in</button>
                      )
                    )}
                    {appointment.status === "BOOKED" && (
                      rescheduleTargetId === appointment.id ? (
                        <span style={{ display: "inline-flex", gap: "4px", alignItems: "center" }}>
                          <input
                            type="date"
                            value={rescheduleForm.newDate}
                            onChange={(e) => setRescheduleForm({ ...rescheduleForm, newDate: e.target.value })}
                          />
                          <select
                            value={rescheduleForm.newStartTime}
                            onChange={(e) => setRescheduleForm({ ...rescheduleForm, newStartTime: e.target.value })}
                          >
                            {SLOT_TIMES.map((time) => (
                              <option key={time} value={time}>{time}</option>
                            ))}
                          </select>
                          <button type="button" onClick={() => handleReschedule(appointment.id)}>Lưu</button>
                          <button type="button" onClick={() => setRescheduleTargetId(null)}>Huỷ</button>
                        </span>
                      ) : (
                        <button type="button" onClick={() => openReschedule(appointment)}>Đổi lịch</button>
                      )
                    )}
                    {appointment.status === "CHECKED_IN" && (
                      completeTargetId === appointment.id ? (
                        <span style={{ display: "inline-flex", gap: "4px", alignItems: "center" }}>
                          <input
                            style={{ width: "80px" }}
                            placeholder="Phí DV"
                            value={completeForm.serviceFee}
                            onChange={(e) => setCompleteForm({ ...completeForm, serviceFee: e.target.value })}
                          />
                          <input
                            style={{ width: "90px" }}
                            placeholder="Mã giảm giá"
                            value={completeForm.discountCode}
                            onChange={(e) => setCompleteForm({ ...completeForm, discountCode: e.target.value })}
                          />
                          <button type="button" onClick={() => handleComplete(appointment.id)}>Xác nhận</button>
                          <button type="button" onClick={() => setCompleteTargetId(null)}>Huỷ</button>
                        </span>
                      ) : (
                        <button type="button" onClick={() => openComplete(appointment)}>Hoàn tất</button>
                      )
                    )}
                    <button type="button" onClick={() => handleViewHistory(appointment.id)}>Lịch sử</button>
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="card">
        <h3>Báo cáo theo bác sĩ</h3>
        <form className="filter-row" onSubmit={handleLoadReport}>
          <label>
            Từ ngày{" "}
            <input type="date" value={reportRange.from} onChange={(e) => setReportRange({ ...reportRange, from: e.target.value })} />
          </label>
          <label>
            Đến ngày{" "}
            <input type="date" value={reportRange.to} onChange={(e) => setReportRange({ ...reportRange, to: e.target.value })} />
          </label>
          <button type="submit">Xem báo cáo</button>
        </form>
        {reportDoctors.length > 0 && (
          <table>
            <thead>
              <tr>
                <th>ID</th><th>Bác sĩ</th><th>Chuyên khoa</th><th>Số lượt khám xong</th><th>Số lịch bị huỷ</th><th>Doanh thu</th>
              </tr>
            </thead>
            <tbody>
              {reportDoctors.map((doc) => (
                <tr key={doc.doctorId}>
                  <td>{doc.doctorId}</td>
                  <td>{doc.doctorName}</td>
                  <td>{doc.specialty}</td>
                  <td>{doc.completedCount}</td>
                  <td>{doc.cancelledCount}</td>
                  <td>{money(doc.revenue)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>

      {historyView && (
        <div className="card">
          <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center" }}>
            <h3>Lịch sử đổi lịch #{historyView.appointmentId}</h3>
            <button type="button" onClick={() => setHistoryView(null)}>Đóng</button>
          </div>
          {historyView.history.length === 0 ? (
            <p>Chưa có lịch sử đổi lịch trong bảng reschedule_history.</p>
          ) : (
            <table>
              <thead>
                <tr>
                  <th>ID</th><th>Ngày cũ</th><th>Giờ cũ</th><th>Ngày mới</th><th>Giờ mới</th><th>Phí đổi</th><th>Ngày thực hiện</th>
                </tr>
              </thead>
              <tbody>
                {historyView.history.map((item) => (
                  <tr key={item.id}>
                    <td>{item.id}</td>
                    <td>{item.oldDate}</td>
                    <td>{item.oldTime}</td>
                    <td>{item.newDate}</td>
                    <td>{item.newTime}</td>
                    <td>{money(item.fee)}</td>
                    <td>{item.rescheduledDate}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}
    </div>
  );
}

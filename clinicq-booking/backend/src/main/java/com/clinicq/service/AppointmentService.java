package com.clinicq.service;

import com.clinicq.dto.CheckInRequest;
import com.clinicq.dto.CompleteAppointmentRequest;
import com.clinicq.dto.CreateAppointmentRequest;
import com.clinicq.dto.DoctorReportItem;
import com.clinicq.dto.RescheduleRequest;
import com.clinicq.exception.ApiException;
import com.clinicq.model.Appointment;
import com.clinicq.model.AppointmentStatus;
import com.clinicq.model.Doctor;
import com.clinicq.model.RescheduleHistory;
import com.clinicq.model.Specialty;
import com.clinicq.repository.AppointmentRepository;
import com.clinicq.repository.DoctorRepository;
import com.clinicq.repository.RescheduleHistoryRepository;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AppointmentService {
  public static final LocalTime MORNING_FIRST_SLOT = LocalTime.of(8, 0);
  public static final LocalTime MORNING_LAST_SLOT = LocalTime.of(11, 30);
  public static final LocalTime AFTERNOON_FIRST_SLOT = LocalTime.of(13, 30);
  public static final LocalTime AFTERNOON_LAST_SLOT = LocalTime.of(16, 30);
  /** Every status except CANCELLED keeps the doctor's slot. */
  private static final List<AppointmentStatus> SLOT_HOLDING_STATUSES =
      List.of(AppointmentStatus.BOOKED, AppointmentStatus.CHECKED_IN, AppointmentStatus.COMPLETED);

  private final AppointmentRepository appointmentRepository;
  private final DoctorRepository doctorRepository;
  private final RescheduleHistoryRepository rescheduleHistoryRepository;
  private final String configuredToday;

  public AppointmentService(
      AppointmentRepository appointmentRepository,
      DoctorRepository doctorRepository,
      RescheduleHistoryRepository rescheduleHistoryRepository,
      @Value("${clinicq.today:2026-12-23}") String configuredToday) {
    this.appointmentRepository = appointmentRepository;
    this.doctorRepository = doctorRepository;
    this.rescheduleHistoryRepository = rescheduleHistoryRepository;
    this.configuredToday = configuredToday;
  }

  public LocalDate getToday() {
    return LocalDate.parse(configuredToday);
  }

  public LocalDate parseStrictDate(String rawDate, String fieldName) {
    if (rawDate == null || !rawDate.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must be a valid YYYY-MM-DD date");
    }
    try {
      return LocalDate.parse(rawDate);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is not a valid calendar date");
    }
  }

  /** Any real clock time written as HH:mm (00:00 - 23:59). */
  public LocalTime parseClockTime(String rawTime, String fieldName) {
    if (rawTime == null || !rawTime.matches("^\\d{2}:\\d{2}$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must be a valid HH:mm time");
    }
    try {
      return LocalTime.parse(rawTime);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is not a valid time");
    }
  }

  /** A slot starts at :00 or :30, from 08:00 to 11:30 or from 13:30 to 16:30, and lasts 30 minutes. */
  public LocalTime parseSlotTime(String rawTime, String fieldName) {
    LocalTime time = parseClockTime(rawTime, fieldName);
    boolean onGrid = time.getMinute() == 0 || time.getMinute() == 30;
    boolean morning = !time.isBefore(MORNING_FIRST_SLOT) && !time.isAfter(MORNING_LAST_SLOT);
    boolean afternoon = !time.isBefore(AFTERNOON_FIRST_SLOT) && !time.isAfter(AFTERNOON_LAST_SLOT);
    if (!onGrid || !(morning || afternoon)) {
      throw new ApiException(HttpStatus.BAD_REQUEST,
          fieldName + " must be a slot at :00 or :30, 08:00-11:30 or 13:30-16:30");
    }
    return time;
  }

  public List<Doctor> listDoctors() {
    return doctorRepository.findAllByOrderByIdAsc();
  }

  public List<Appointment> listAppointments(String statusFilter, String specialtyFilter, String patientFilter) {
    AppointmentStatus status = null;
    if (statusFilter != null && !statusFilter.isEmpty()) {
      try {
        status = AppointmentStatus.valueOf(statusFilter);
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid status filter");
      }
    }

    Specialty specialty = null;
    if (specialtyFilter != null && !specialtyFilter.isEmpty()) {
      try {
        specialty = Specialty.valueOf(specialtyFilter);
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid specialty filter");
      }
    }

    List<Appointment> appointments = appointmentRepository.findAllByOrderByIdAsc();
    if (status != null) {
      final AppointmentStatus targetStatus = status;
      appointments = appointments.stream().filter(a -> a.getStatus() == targetStatus).toList();
    }
    if (specialty != null) {
      final Specialty targetSpecialty = specialty;
      appointments = appointments.stream()
          .filter(a -> a.getDoctor() != null && a.getDoctor().getSpecialty() == targetSpecialty)
          .toList();
    }
    String trimmedPatient = patientFilter == null ? "" : patientFilter.trim();
    if (!trimmedPatient.isEmpty()) {
      String needle = trimmedPatient.toLowerCase(Locale.ROOT);
      appointments = appointments.stream()
          .filter(a -> a.getPatientName().toLowerCase(Locale.ROOT).contains(needle))
          .toList();
    }
    return appointments;
  }

  public Appointment checkIn(Long id, CheckInRequest request) {
    String rawArrival = request == null ? null : request.getArrivalTime();
    LocalTime arrivalTime = parseClockTime(rawArrival, "arrivalTime");

    Appointment appointment = appointmentRepository.findById(id)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Appointment not found"));

    if (appointment.getStatus() != AppointmentStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED appointments can be checked in");
    }
    if (!appointment.getAppointmentDate().equals(getToday())) {
      throw new ApiException(HttpStatus.CONFLICT, "Can only check in on the appointment date");
    }

    LocalTime latestAllowed = appointment.getStartTime().plusMinutes(15);
    if (arrivalTime.isAfter(latestAllowed)) {
      throw new ApiException(HttpStatus.CONFLICT, "Cannot check in more than 15 minutes late");
    }

    appointment.setStatus(AppointmentStatus.CHECKED_IN);
    appointment.setArrivalTime(arrivalTime);
    return appointmentRepository.save(appointment);
  }

  public static int roundPercentToThousand(int baseAmount, int percent) {
    if (percent <= 0 || baseAmount <= 0) {
      return 0;
    }
    long scaled = (long) baseAmount * percent;
    return (int) (((scaled + 50_000L) / 100_000L) * 1000L);
  }

  @Transactional
  public Map<String, Object> reschedule(Long id, RescheduleRequest request) {
    if (request == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "newDate and newStartTime are required");
    }
    LocalDate newDate = parseStrictDate(request.getNewDate(), "newDate");
    LocalTime newStartTime = parseSlotTime(request.getNewStartTime(), "newStartTime");
    LocalDate today = getToday();
    if (!newDate.isAfter(today) || newDate.isAfter(today.plusDays(14))) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "newDate must be after today and within 14 days");
    }

    Appointment appointment = appointmentRepository.findById(id)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Appointment not found"));

    if (appointment.getStatus() != AppointmentStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED appointments can be rescheduled");
    }
    if (appointment.getAppointmentDate().isBefore(today)) {
      throw new ApiException(HttpStatus.CONFLICT, "Cannot reschedule a past appointment");
    }
    if (newDate.equals(appointment.getAppointmentDate()) && newStartTime.equals(appointment.getStartTime())) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "New date and time must be different from current appointment");
    }
    if (appointment.getRescheduleCount() >= 2) {
      throw new ApiException(HttpStatus.CONFLICT, "Maximum reschedule limit (2) reached");
    }
    if (hasConflict(appointment.getDoctor().getId(), newDate, newStartTime)) {
      throw new ApiException(HttpStatus.CONFLICT, "Doctor already has an appointment in this slot");
    }

    LocalDate oldDate = appointment.getAppointmentDate();
    LocalTime oldTime = appointment.getStartTime();
    long daysNotice = ChronoUnit.DAYS.between(today, oldDate);
    int feePercent = daysNotice >= 3 ? 0 : (daysNotice >= 1 ? 15 : 30);
    int fee = roundPercentToThousand(appointment.getConsultationFee(), feePercent);

    appointment.setAppointmentDate(newDate);
    appointment.setStartTime(newStartTime);
    appointment.setRescheduleCount(appointment.getRescheduleCount() + 1);
    appointment.setRescheduleFee(appointment.getRescheduleFee() + fee);
    Appointment saved = appointmentRepository.save(appointment);

    RescheduleHistory entry = new RescheduleHistory();
    entry.setAppointment(saved);
    entry.setOldDate(oldDate);
    entry.setOldTime(oldTime);
    entry.setNewDate(newDate);
    entry.setNewTime(newStartTime);
    entry.setFee(fee);
    entry.setRescheduledDate(today);
    rescheduleHistoryRepository.save(entry);

    List<RescheduleHistory> history = rescheduleHistoryRepository.findByAppointmentIdOrderByIdAsc(id);
    return Map.of("appointment", saved, "fee", fee, "history", history);
  }

  public List<RescheduleHistory> getRescheduleHistory(Long id) {
    if (!appointmentRepository.existsById(id)) {
      throw new ApiException(HttpStatus.NOT_FOUND, "Appointment not found");
    }
    return rescheduleHistoryRepository.findByAppointmentIdOrderByIdAsc(id);
  }

  private int parseServiceFee(Object rawFee) {
    if (rawFee == null) {
      return 0;
    }
    if (rawFee instanceof Integer integerVal) {
      if (integerVal < 0) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "serviceFee must be >= 0");
      }
      return integerVal;
    }
    if (rawFee instanceof Long longVal) {
      if (longVal < 0 || longVal > Integer.MAX_VALUE) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "serviceFee must be a valid non-negative integer");
      }
      return longVal.intValue();
    }
    throw new ApiException(HttpStatus.BAD_REQUEST, "serviceFee must be a non-negative integer");
  }

  public Appointment completeAppointment(Long id, CompleteAppointmentRequest request) {
    int serviceFee = parseServiceFee(request == null ? null : request.getServiceFee());
    String rawCode = request == null ? null : request.getDiscountCode();
    String appliedCode = null;
    if (rawCode != null && !rawCode.isEmpty()) {
      if (!"HEALTH10".equals(rawCode)) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid discountCode");
      }
      appliedCode = "HEALTH10";
    }

    Appointment appointment = appointmentRepository.findById(id)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Appointment not found"));

    if (appointment.getStatus() != AppointmentStatus.CHECKED_IN) {
      throw new ApiException(HttpStatus.CONFLICT, "Only CHECKED_IN appointments can be completed");
    }

    int discountAmount = 0;
    if (appliedCode != null) {
      int rawDiscount = roundPercentToThousand(appointment.getConsultationFee() + serviceFee, 10);
      discountAmount = Math.min(50_000, rawDiscount);
    }
    int totalAmount = appointment.getConsultationFee()
        + appointment.getRescheduleFee()
        + serviceFee
        - discountAmount;

    appointment.setServiceFee(serviceFee);
    appointment.setDiscountCode(appliedCode);
    appointment.setDiscountAmount(discountAmount);
    appointment.setTotalAmount(totalAmount);
    appointment.setStatus(AppointmentStatus.COMPLETED);
    appointment.setCompletedDate(getToday());
    return appointmentRepository.save(appointment);
  }

  public List<DoctorReportItem> getDoctorReport(String rawFrom, String rawTo) {
    LocalDate from = parseStrictDate(rawFrom, "from");
    LocalDate to = parseStrictDate(rawTo, "to");
    if (from.isAfter(to)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "from must be on or before to");
    }

    List<Doctor> doctors = doctorRepository.findAllByOrderByIdAsc();
    List<Appointment> inRange = appointmentRepository.findAllByOrderByIdAsc().stream()
        .filter(a -> !a.getAppointmentDate().isBefore(from) && !a.getAppointmentDate().isAfter(to))
        .toList();

    return doctors.stream().map(doctor -> {
      List<Appointment> docAppointments = inRange.stream()
          .filter(a -> a.getDoctor() != null && a.getDoctor().getId().equals(doctor.getId()))
          .toList();
      long completedCount = docAppointments.stream()
          .filter(a -> a.getStatus() == AppointmentStatus.COMPLETED)
          .count();
      long cancelledCount = docAppointments.stream()
          .filter(a -> a.getStatus() == AppointmentStatus.CANCELLED)
          .count();
      long revenue = docAppointments.stream()
          .filter(a -> a.getStatus() == AppointmentStatus.COMPLETED)
          .mapToLong(Appointment::getTotalAmount)
          .sum();
      return new DoctorReportItem(
          doctor.getId(),
          doctor.getName(),
          doctor.getSpecialty(),
          completedCount,
          cancelledCount,
          revenue);
    }).toList();
  }

  private boolean hasConflict(Long doctorId, LocalDate date, LocalTime startTime) {
    return !appointmentRepository
        .findByDoctorIdAndAppointmentDateAndStartTimeAndStatusIn(doctorId, date, startTime, SLOT_HOLDING_STATUSES)
        .isEmpty();
  }

  public Appointment createAppointment(CreateAppointmentRequest request) {
    if (request == null || request.getPatientName() == null || request.getPatientName().isBlank()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "patientName is required");
    }
    if (request.getDoctorId() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "doctorId is required");
    }
    Doctor doctor = doctorRepository.findById(request.getDoctorId())
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Doctor not found"));
    LocalDate appointmentDate = parseStrictDate(request.getAppointmentDate(), "appointmentDate");
    LocalTime startTime = parseSlotTime(request.getStartTime(), "startTime");
    if (appointmentDate.isBefore(getToday())) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "appointmentDate cannot be in the past");
    }
    if (hasConflict(doctor.getId(), appointmentDate, startTime)) {
      throw new ApiException(HttpStatus.CONFLICT, "Doctor already has an appointment in this slot");
    }

    Appointment appointment = new Appointment();
    appointment.setDoctor(doctor);
    appointment.setPatientName(request.getPatientName().trim());
    appointment.setAppointmentDate(appointmentDate);
    appointment.setStartTime(startTime);
    appointment.setConsultationFee(doctor.getConsultationFee());
    appointment.setStatus(AppointmentStatus.BOOKED);
    return appointmentRepository.save(appointment);
  }
}

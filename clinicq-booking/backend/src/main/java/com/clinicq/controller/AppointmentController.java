package com.clinicq.controller;

import com.clinicq.dto.CheckInRequest;
import com.clinicq.dto.CompleteAppointmentRequest;
import com.clinicq.dto.CreateAppointmentRequest;
import com.clinicq.dto.RescheduleRequest;
import com.clinicq.model.Appointment;
import com.clinicq.model.RescheduleHistory;
import com.clinicq.service.AppointmentService;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/appointments")
public class AppointmentController {
  private final AppointmentService appointmentService;

  public AppointmentController(AppointmentService appointmentService) {
    this.appointmentService = appointmentService;
  }

  @GetMapping
  public Map<String, List<Appointment>> listAppointments(
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String specialty,
      @RequestParam(required = false) String patient) {
    return Map.of("appointments", appointmentService.listAppointments(status, specialty, patient));
  }

  @PostMapping
  public ResponseEntity<Map<String, Appointment>> createAppointment(@RequestBody CreateAppointmentRequest request) {
    Appointment created = appointmentService.createAppointment(request);
    return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("appointment", created));
  }

  @PostMapping("/{id}/check-in")
  public Map<String, Appointment> checkIn(
      @PathVariable Long id,
      @RequestBody(required = false) CheckInRequest request) {
    Appointment updated = appointmentService.checkIn(id, request);
    return Map.of("appointment", updated);
  }

  @PostMapping("/{id}/reschedule")
  public Map<String, Object> reschedule(
      @PathVariable Long id,
      @RequestBody(required = false) RescheduleRequest request) {
    return appointmentService.reschedule(id, request);
  }

  @GetMapping("/{id}/reschedules")
  public Map<String, Object> getReschedules(@PathVariable Long id) {
    List<RescheduleHistory> history = appointmentService.getRescheduleHistory(id);
    return Map.of("appointmentId", id, "history", history);
  }

  @PostMapping("/{id}/complete")
  public Map<String, Appointment> completeAppointment(
      @PathVariable Long id,
      @RequestBody(required = false) CompleteAppointmentRequest request) {
    Appointment updated = appointmentService.completeAppointment(id, request);
    return Map.of("appointment", updated);
  }
}

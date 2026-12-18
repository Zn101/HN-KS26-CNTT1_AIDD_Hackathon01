package com.clinicq.dto;

import com.clinicq.model.Specialty;

public class DoctorReportItem {
  private final Long doctorId;
  private final String doctorName;
  private final Specialty specialty;
  private final long completedCount;
  private final long cancelledCount;
  private final long revenue;

  public DoctorReportItem(
      Long doctorId,
      String doctorName,
      Specialty specialty,
      long completedCount,
      long cancelledCount,
      long revenue) {
    this.doctorId = doctorId;
    this.doctorName = doctorName;
    this.specialty = specialty;
    this.completedCount = completedCount;
    this.cancelledCount = cancelledCount;
    this.revenue = revenue;
  }

  public Long getDoctorId() { return doctorId; }
  public String getDoctorName() { return doctorName; }
  public Specialty getSpecialty() { return specialty; }
  public long getCompletedCount() { return completedCount; }
  public long getCancelledCount() { return cancelledCount; }
  public long getRevenue() { return revenue; }
}

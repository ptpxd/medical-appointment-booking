package hu.medicalappointment.booking.common.application;

/** Egy beviteli mező hibája magyar, felhasználónak szóló üzenettel; a {@code field} a kérés mezőneve. */
public record FieldError(String field, String message) {}

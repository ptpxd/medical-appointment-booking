package hu.medicalappointment.booking.common.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;

/**
 * Az API egységes hibaformája (RFC 9457, {@code application/problem+json}). A {@code type} stabil azonosító,
 * amelyre a kliens ágazhat; a {@code title} és a {@code detail} magyar, megjeleníthető szöveg.
 */
public final class ProblemResponses {
 public static final URI VALIDATION = type("validation");
 public static final URI NOT_FOUND = type("not-found");
 public static final URI CONFLICT = type("conflict");
 public static final URI TOO_MANY_REQUESTS = type("too-many-requests");
 public static final URI UNAVAILABLE = type("unavailable");
 public static final URI UNAUTHORIZED = type("unauthorized");
 public static final URI FORBIDDEN = type("forbidden");
 public static final URI INTERNAL = type("internal");

 private static final ObjectMapper JSON = new ObjectMapper();

 private ProblemResponses() {}

 private static URI type(String name) {
  return URI.create("urn:idopontfoglalo:problem:" + name);
 }

 public static ProblemDetail problem(HttpStatus status, URI type, String title, String detail) {
  ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
  problem.setType(type);
  problem.setTitle(title);
  return problem;
 }

 /** Szűrőből (a kontrollereken kívülről) írt hibaválasz, például 401, 403 és 429 esetén. */
 public static void write(HttpServletResponse response, HttpStatus status, URI type, String title, String detail)
     throws IOException {
  var body = new LinkedHashMap<String, Object>();
  body.put("type", type.toString());
  body.put("title", title);
  body.put("status", status.value());
  body.put("detail", detail);
  response.setStatus(status.value());
  response.setCharacterEncoding(StandardCharsets.UTF_8.name());
  response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
  response.setHeader("Cache-Control", "no-store");
  JSON.writeValue(response.getOutputStream(), body);
 }
}

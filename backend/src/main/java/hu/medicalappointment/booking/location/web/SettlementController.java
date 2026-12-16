package hu.medicalappointment.booking.location.web;

import hu.medicalappointment.booking.location.application.SettlementDirectory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Településjavaslatok az űrlapok automatikus kiegészítéséhez. */
@RestController
public class SettlementController {
 private final SettlementDirectory directory;

 public SettlementController(SettlementDirectory directory) {
  this.directory = directory;
 }

 public record SettlementSuggestion(Integer id, String label) {}

 @GetMapping("/api/settlements")
 public List<SettlementSuggestion> search(@RequestParam(defaultValue = "") String q) {
  return directory.search(q).stream().map(s -> new SettlementSuggestion(s.getId(), s.getLabel())).toList();
 }
}

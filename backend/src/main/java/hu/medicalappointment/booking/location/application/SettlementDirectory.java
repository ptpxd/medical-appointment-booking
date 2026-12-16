package hu.medicalappointment.booking.location.application;

import hu.medicalappointment.booking.location.domain.Settlement;
import hu.medicalappointment.booking.location.infrastructure.SettlementJpaRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A felhasználó által begépelt település („7675 Kővágótöttös” vagy „Kővágótöttös”) feloldása. */
@Service
@Transactional(readOnly = true)
public class SettlementDirectory {
 private static final Pattern POSTAL_AND_NAME = Pattern.compile("^(\\d{4})\\s+(.+)$");
 private static final int SEARCH_LIMIT = 20;
 private final SettlementJpaRepository settlements;

 public SettlementDirectory(SettlementJpaRepository settlements) {
  this.settlements = settlements;
 }

 public Optional<Settlement> findById(Integer id) {
  return id == null ? Optional.empty() : settlements.findById(id);
 }

 public List<Settlement> search(String prefix) {
  // A LIKE-minta helyettesítő karaktereit kiszűrjük, hogy a bemenet csak előtagként működjön.
  String cleaned = prefix == null ? "" : prefix.strip().replaceAll("[%_\\\\]", "");
  if (cleaned.length() < 2) return List.of();
  return settlements.search(cleaned, PageRequest.of(0, SEARCH_LIMIT));
 }

 /**
  * Irányítószámmal együtt mindig egyértelmű. Csak névvel akkor fogadjuk el, ha az összes azonos nevű
  * bejegyzés ugyanarra a pontra esik (például Budapest kerületi irányítószámai).
  *
  * @throws IllegalArgumentException magyar nyelvű, felhasználónak szóló üzenettel
  */
 public Settlement resolve(String input) {
  String text = input == null ? "" : input.strip().replaceAll("\\s+", " ");
  if (text.isEmpty()) throw new IllegalArgumentException("Adja meg a települést.");
  Matcher matcher = POSTAL_AND_NAME.matcher(text);
  if (matcher.matches()) {
   return settlements.findByPostalCodeAndName(matcher.group(1), matcher.group(2))
       .orElseThrow(() -> new IllegalArgumentException("Ilyen irányítószámú település nem található: " + text));
  }
  List<Settlement> byName = settlements.findByName(text);
  if (byName.isEmpty()) throw new IllegalArgumentException("Ilyen település nem található: " + text);
  Settlement first = byName.get(0);
  boolean samePlace = byName.stream().allMatch(s ->
      s.getLatitude() == first.getLatitude() && s.getLongitude() == first.getLongitude());
  if (!samePlace) {
   throw new IllegalArgumentException("Több „" + text + "” nevű település van; válassza ki a listából irányítószámmal együtt.");
  }
  return first;
 }
}

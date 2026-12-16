package hu.medicalappointment.booking.common.infrastructure;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Egy modul leveleinek szövege. A szöveg küldéskor készül, így a sorban nincs érvényes hivatkozás.
 * Üres eredmény: a levél már értelmetlen (például lejárt foglalás megerősítése), ezért eldobható.
 */
public interface EmailMessageRenderer {
 Set<String> kinds();

 Optional<EmailMessage> render(String kind, UUID referenceId, String recipientEmail);

 record EmailMessage(String subject, String body) {}
}

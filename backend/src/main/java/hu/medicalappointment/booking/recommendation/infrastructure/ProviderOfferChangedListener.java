package hu.medicalappointment.booking.recommendation.infrastructure;

import hu.medicalappointment.booking.common.application.ProviderOfferChanged;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * A szolgáltató időpontjainak, szolgáltatásainak vagy profiljának sikeres módosítása után azonnal frissíti az
 * ajánlási olvasómodellt, így az új időpont rögtön ajánlható. A frissítés a véglegesítés után, saját tranzakcióban
 * fut (REQUIRES_NEW: az eredeti tranzakció ekkor már lezárult); hibája nem érinti a már sikeres műveletet,
 * naplózzuk, és az időszakos újraépítés pótolja.
 */
@Component
public class ProviderOfferChangedListener {
 private static final Logger log = LoggerFactory.getLogger(ProviderOfferChangedListener.class);
 private final RecommendationProjection projection;
 private final TransactionTemplate newTransaction;

 public ProviderOfferChangedListener(RecommendationProjection projection, PlatformTransactionManager transactions) {
  this.projection = projection;
  this.newTransaction = new TransactionTemplate(transactions);
  this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
 }

 @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
 public void refresh(ProviderOfferChanged event) {
  try {
   newTransaction.executeWithoutResult(status -> projection.refresh(event.providerProfileId()));
  } catch (RuntimeException exception) {
   log.error("Az ajánlási olvasómodell frissítése nem sikerült (szolgáltató: {}); az időszakos újraépítés pótolja.",
       event.providerProfileId(), exception);
  }
 }
}

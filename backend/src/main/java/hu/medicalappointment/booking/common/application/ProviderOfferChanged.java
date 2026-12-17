package hu.medicalappointment.booking.common.application;

import java.util.UUID;

/**
 * Alkalmazáson belüli esemény: egy szolgáltató kínálata (időpontjai, szolgáltatásai vagy profilja) megváltozott.
 * A közzétevő tranzakciójának véglegesítése után az ajánlási olvasómodell frissíti az érintett szolgáltatót.
 */
public record ProviderOfferChanged(UUID providerProfileId) {}

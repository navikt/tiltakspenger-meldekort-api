package no.nav.tiltakspenger.meldekort.microfrontend

import no.nav.tiltakspenger.libs.common.SakId
import no.nav.tiltakspenger.libs.common.personopplysning.Fnr
import java.time.Instant

/**
 * En sak som står i kø for microfrontend-vurdering, med det [VurderMicrofrontendJobb] trenger.
 * Eies av microfrontend-pakken; ikke knyttet til [no.nav.tiltakspenger.meldekort.sak.Sak].
 *
 * @param aktiv Status vi sist meldte til Team Min Side, eller `null` dersom vi aldri har meldt noe for saken.
 * @param sistFlaggetTidspunkt Optimistisk lås for [MicrofrontendRepo.markerMicrofrontendVurdert].
 * Tidspunktet er et [Instant] slik at sammenligningen mot TIMESTAMPTZ ikke påvirkes av overgang mellom sommer- og normaltid.
 */
data class MicrofrontendSak(
    val sakId: SakId,
    val fnr: Fnr,
    val aktiv: Boolean?,
    val sistFlaggetTidspunkt: Instant?,
)

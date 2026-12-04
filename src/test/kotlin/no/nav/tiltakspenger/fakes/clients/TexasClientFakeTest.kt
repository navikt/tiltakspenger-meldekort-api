package no.nav.tiltakspenger.fakes.clients

import no.nav.tiltakspenger.libs.common.fixedClock
import no.nav.tiltakspenger.libs.texas.client.TexasClientFake
import no.nav.tiltakspenger.libs.texas.client.introspeksjonssvarFraJwt

/**
 * Fake av [no.nav.tiltakspenger.libs.texas.client.TexasClient] for tester.
 *
 * I motsetning til en fake som er låst til én bruker, dekoder denne selve bearer-token-et (en ekte JWT bygget av [no.nav.tiltakspenger.meldekort.infra.routes.JwtGenerator]) og speiler claimsene tilbake i introspeksjonen — slik den ekte Texas-tjenesten gjør.
 * Hvilken person et kall autentiseres som, styres altså av `pid`-claimet i token-et.
 *
 * Konsekvens: en test-kontekst er ikke knyttet til ett bestemt fødselsnummer.
 * Vil du teste flere personer i samme test, send ulike `fnr` til route-hjelperne (de bygger token med riktig `pid`).
 */
class TexasClientFakeTest :
    TexasClientFake(
        clock = fixedClock,
        ukjentToken = { token, _ -> introspeksjonssvarFraJwt(token) },
    )

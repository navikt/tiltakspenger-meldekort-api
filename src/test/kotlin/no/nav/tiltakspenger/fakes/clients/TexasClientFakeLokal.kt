package no.nav.tiltakspenger.fakes.clients

import no.nav.tiltakspenger.libs.texas.client.TexasClientFake
import no.nav.tiltakspenger.libs.texas.client.TexasIntrospectionResponse
import java.time.Clock

/**
 * Fake av [no.nav.tiltakspenger.libs.texas.client.TexasClient] for lokal kjøring.
 * Godtar alle tokens og bruker tokenet som fnr for enkelt å bytte mellom forskjellige brukere i frontend.
 */
class TexasClientFakeLokal(clock: Clock) :
    TexasClientFake(
        clock = clock,
        ukjentToken = { fnrOgToken, _ ->
            TexasIntrospectionResponse(
                active = true,
                error = null,
                groups = null,
                roles = null,
                other = mutableMapOf("pid" to fnrOgToken),
            )
        },
    )

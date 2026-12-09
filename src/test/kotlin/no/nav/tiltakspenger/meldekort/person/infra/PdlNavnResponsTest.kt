package no.nav.tiltakspenger.meldekort.person.infra

import arrow.core.left
import arrow.core.right
import io.kotest.matchers.shouldBe
import no.nav.tiltakspenger.libs.personklient.infra.pdl.FellesPersonklientError
import no.nav.tiltakspenger.objectmothers.ObjectMother
import org.junit.jupiter.api.Test

class PdlNavnResponsTest {

    @Test
    fun `tolker navnet fra data-delen av PDL-svaret`() {
        //language=JSON
        val data = """
            {
              "hentPerson": {
                "navn": [
                  {
                    "fornavn": "OLA",
                    "mellomnavn": "MELLOM",
                    "etternavn": "NORDMANN",
                    "folkeregistermetadata": {
                      "aarsak": null,
                      "ajourholdstidspunkt": "2022-06-17T09:31:26",
                      "gyldighetstidspunkt": "2022-06-17T09:31:26",
                      "kilde": "Dolly",
                      "opphoerstidspunkt": null,
                      "sekvens": null
                    },
                    "metadata": {
                      "endringer": [
                        {
                          "kilde": "Dolly",
                          "registrert": "2022-06-17T09:31:26",
                          "registrertAv": "Folkeregisteret",
                          "systemkilde": "FREG",
                          "type": "OPPRETT"
                        }
                      ],
                      "master": "FREG"
                    }
                  }
                ]
              }
            }
        """.trimIndent()

        data.tilNavn() shouldBe ObjectMother.navn(fornavn = "OLA", mellomnavn = "MELLOM", etternavn = "NORDMANN").right()
    }

    @Test
    fun `svar uten person gir ResponsManglerData`() {
        """{ "hentPerson": null }""".tilNavn() shouldBe FellesPersonklientError.ResponsManglerData.left()
    }
}

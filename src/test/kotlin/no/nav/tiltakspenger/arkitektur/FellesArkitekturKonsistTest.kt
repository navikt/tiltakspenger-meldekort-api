package no.nav.tiltakspenger.arkitektur

import com.lemonappdev.konsist.api.Konsist
import no.nav.tiltakspenger.libs.konsist.BoundaryKlasser
import no.nav.tiltakspenger.libs.konsist.DomeneImportWhitelist
import no.nav.tiltakspenger.libs.konsist.EnSetningPerLinje
import no.nav.tiltakspenger.libs.konsist.InfraImport
import no.nav.tiltakspenger.libs.konsist.IngenAndreHttpKlienter
import no.nav.tiltakspenger.libs.konsist.IngenBackticksUtenMellomrom
import no.nav.tiltakspenger.libs.konsist.IngenClockDefault
import no.nav.tiltakspenger.libs.konsist.IngenClockSystem
import no.nav.tiltakspenger.libs.konsist.IngenGlobalMocking
import no.nav.tiltakspenger.libs.konsist.IngenHardkodedeFnr
import no.nav.tiltakspenger.libs.konsist.IngenImportKunForKDoc
import no.nav.tiltakspenger.libs.konsist.IngenInternalModifier
import no.nav.tiltakspenger.libs.konsist.IngenJUnit4
import no.nav.tiltakspenger.libs.konsist.IngenJUnitLivssyklus
import no.nav.tiltakspenger.libs.konsist.IngenJackson2
import no.nav.tiltakspenger.libs.konsist.IngenJupiterAsserts
import no.nav.tiltakspenger.libs.konsist.IngenLocalDateTimeNow
import no.nav.tiltakspenger.libs.konsist.IngenLokaleJacksonMappere
import no.nav.tiltakspenger.libs.konsist.IngenMuterbareTestfelter
import no.nav.tiltakspenger.libs.konsist.IngenNowUtenClock
import no.nav.tiltakspenger.libs.konsist.IsolertDatabasetestKonvensjon
import no.nav.tiltakspenger.libs.konsist.JsonbSkriving
import no.nav.tiltakspenger.libs.konsist.LoggmaskertDeklarererToString
import no.nav.tiltakspenger.libs.konsist.RouteBuilderKontrakt
import no.nav.tiltakspenger.libs.konsist.Testparallellitet
import no.nav.tiltakspenger.libs.konsist.TilstandsfulleTyperBareIKlasser
import no.nav.tiltakspenger.libs.konsist.WireMockKunForWireFormat
import org.junit.jupiter.api.Test
import java.nio.file.Path

/**
 * Kjører de delte arkitekturreglene fra tiltakspenger-libs (`konsist-regler`) på dette repoet.
 */
class FellesArkitekturKonsistTest {
    @Test
    fun `produksjonskode bruker Jackson 3, ikke Jackson 2`() {
        IngenJackson2.assert(Konsist.scopeFromProduction())
    }

    /**
     * `internal` avgrenser til kompileringsmodulen, og dette er et enmodul-repo som ikke publiseres.
     * Modifikatoren ville derfor sett ut som en tilgangsgrense uten å være en; `private` er den eneste grensen vi faktisk har her.
     */
    @Test
    fun `ingen internal-modifikator`() {
        IngenInternalModifier.assert(Konsist.scopeFromProject())
    }

    @Test
    fun `testkode bruker JUnit 5, ikke JUnit 4`() {
        IngenJUnit4.assert(Konsist.scopeFromTest())
    }

    @Test
    fun `testkode bruker Kotest assertions, ikke Jupiter Assertions`() {
        IngenJupiterAsserts.assert(Konsist.scopeFromTest())
    }

    @Test
    fun `ingen lokale Jackson-mappere — bruk objectMapper fra libs-json`() {
        IngenLokaleJacksonMappere.assert(Konsist.scopeFromProject())
    }

    @Test
    fun `henter aldri nåtid uten Clock`() {
        IngenNowUtenClock.assert(Konsist.scopeFromProject())
    }

    @Test
    fun `bruk nå fra libs-common, ikke LocalDateTime-now`() {
        IngenLocalDateTimeNow.assert(Konsist.scopeFromProduction())
    }

    @Test
    fun `Clock-parametre har ikke default-verdi i produksjonskode`() {
        IngenClockDefault.assert(Konsist.scopeFromProduction())
    }

    /**
     * Systemklokka hentes kun der applikasjonen settes sammen: `Application.kt` i prod og `LokalMain.kt` for lokal kjøring.
     * Alle andre steder tar imot `Clock` som parameter, og tester bruker `fixedClock`/`TikkendeKlokke`.
     * Scope er hele prosjektet, ikke bare produksjonskoden — det var nettopp testkoden som hadde brudd her.
     */
    @Test
    fun `henter aldri systemklokka utenfor composition root`() {
        IngenClockSystem.assert(
            Konsist.scopeFromProject(),
            unntatteFilstier = setOf("meldekort/infra/Application.kt", "tiltakspenger/LokalMain.kt"),
        )
    }

    /**
     * Produksjonskoden er fri for andre HTTP-klienter etter httpklient-migreringen, så regelen trenger ingen unntak her.
     */
    @Test
    fun `ingen andre http-klienter enn libs httpklient i produksjonskode`() {
        IngenAndreHttpKlienter.assertIngenKlienterIProduksjonskode(Konsist.scopeFromProduction())
    }

    /**
     * Testkoden får bruke `testApplication`-klienten, som kjører i minnet uten sokkel, men ikke lage ekte nettverksklienter.
     * Eksterne kall testes med produksjonsklienten over `FakeHttpTransport`, ikke med en klientmotor eller et fremmed klientbibliotek.
     */
    @Test
    fun `ingen ekte http-klienter i testkode`() {
        IngenAndreHttpKlienter.assertIngenKlienterITestkode(Konsist.scopeFromTest())
    }

    /** Fanger en klientavhengighet som er deklarert i byggfila, også før noen har tatt den i bruk. */
    @Test
    fun `ingen andre http-klienter deklarert i byggfila`() {
        IngenAndreHttpKlienter.assertIngenKlientavhengigheter(repoRot())
    }

    @Test
    fun `kdoc og kommentarer har maks en setning per linje`() {
        EnSetningPerLinje.assertFlereSetningerIKommentarer(Konsist.scopeFromProject())
    }

    @Test
    fun `kdoc og kommentarer brekker ikke en setning over flere linjer`() {
        EnSetningPerLinje.assertBrukneSetningerIKommentarer(Konsist.scopeFromProject())
    }

    @Test
    fun `markdown-filer har maks en setning per linje`() {
        EnSetningPerLinje.assertFlereSetningerIMarkdown(repoRot())
    }

    @Test
    fun `markdown-filer brekker ikke en setning over flere linjer`() {
        EnSetningPerLinje.assertBrukneSetningerIMarkdown(repoRot())
    }

    @Test
    fun `kun infra-pakker kan importere infra-pakker`() {
        InfraImport.assert(Konsist.scopeFromProduction())
    }

    @Test
    fun `domene-filer importerer kun tillatte pakker`() {
        DomeneImportWhitelist.assert(
            scope = Konsist.scopeFromProduction(),
            erDomenepakke = { pakke -> pakke.startsWith("no.nav.tiltakspenger.meldekort") },
            tillattePakker = listOf(
                "arrow.core",
                "io.github.oshai.kotlinlogging",
                "java.time",
                "java.util",
                "kotlin",
                "no.nav.tiltakspenger.libs.common",
                "no.nav.tiltakspenger.libs.dato",
                "no.nav.tiltakspenger.libs.httpklient",
                "no.nav.tiltakspenger.libs.logging",
                "no.nav.tiltakspenger.libs.meldekort",
                "no.nav.tiltakspenger.libs.periode",
                "no.nav.tiltakspenger.libs.persistering.domene",
                "no.nav.tiltakspenger.meldekort",
            ),
        )
    }

    @Test
    fun `boundary-klasser ligger i infra-pakker`() {
        BoundaryKlasser.assert(Konsist.scopeFromProduction())
    }

    @Test
    fun `ingen import brukes bare i kdoc`() {
        IngenImportKunForKDoc.assert(Konsist.scopeFromProject())
    }

    @Test
    fun `ingen ellevesifrede tall er hardkodet`() {
        IngenHardkodedeFnr.assert(repoRot())
    }

    @Test
    fun `loggmaskerte dataklasser deklarerer sin egen toString`() {
        LoggmaskertDeklarererToString.assert(Konsist.scopeFromProduction())
    }

    @Test
    fun `tilstandsfulle typer lever bare i klasser`() {
        TilstandsfulleTyperBareIKlasser.assert(
            Konsist.scopeFromProduction(),
            unntatteFilstier = setOf(
                "meldekort/infra/Application.kt",
                "meldekort/infra/Jobber.kt",
                "meldekort/infra/KafkaConsumers.kt",
            ),
        )
    }

    @Test
    fun `ingen global mocking i tester`() {
        IngenGlobalMocking.assert(Konsist.scopeFromTest())
    }

    @Test
    fun `ingen junit-livssyklus i tester`() {
        IngenJUnitLivssyklus.assert(Konsist.scopeFromTest())
    }

    @Test
    fun `ingen muterbare felter i testklasser`() {
        IngenMuterbareTestfelter.assert(Konsist.scopeFromTest())
    }

    /**
     * `DokarkivClientTest` og `PdfgenrsClientTest` har én wire-format-test hver over ekte transport; alle andre tester bruker `FakeHttpTransport`.
     * Denne testfila selv importerer regelen og står derfor i lista.
     */
    @Test
    fun `wiremock brukes kun for wire-format-tester`() {
        WireMockKunForWireFormat.assert(
            Konsist.scopeFromTest(),
            tillatteFiler = setOf(
                "arkitektur/FellesArkitekturKonsistTest.kt",
                "journalføring/infra/DokarkivClientTest.kt",
                "journalføring/infra/PdfgenrsClientTest.kt",
            ),
        )
    }

    @Test
    fun `jsonb-parametre skrives som bar cast`() {
        JsonbSkriving.assertBarCast(Konsist.scopeFromProduction())
    }

    @Test
    fun `ingen PGobject i produksjonskode`() {
        JsonbSkriving.assertIngenPGobject(Konsist.scopeFromProduction())
    }

    @Test
    fun `jsonb-skanningen treffer databaselaget`() {
        JsonbSkriving.assertFinnerJsonbParametre(Konsist.scopeFromProduction(), minstAntallFiler = 2)
    }

    @Test
    fun `ingen backticks uten mellomrom`() {
        IngenBackticksUtenMellomrom.assert(Konsist.scopeFromProject())
    }

    @Test
    fun `testparallellitet er konfigurert likt i build-gradle-kts og junit-platform-properties`() {
        Testparallellitet.assert(
            repoRot(),
            ekstraInnstillinger = mapOf("junit.jupiter.testinstance.lifecycle.default" to "per_class"),
        )
    }

    @Test
    fun `alle isolerte databasetester har IsolatedDatabaseTest-annotasjon`() {
        IsolertDatabasetestKonvensjon.assertRunIsolatedHarAnnotasjon(Konsist.scopeFromTest())
    }

    @Test
    fun `alle isolerte databasetester begrunner hvorfor de er isolerte`() {
        IsolertDatabasetestKonvensjon.assertRunIsolatedHarBegrunnelse(Konsist.scopeFromTest())
    }

    @Test
    fun `route-buildere i test bruker ForventetRespons i stedet for flate forventet-parametre`() {
        RouteBuilderKontrakt.assertForventetParametre(
            Konsist.scopeFromTest(),
            builderFilPredikat = { fil -> fil.path.endsWith("Request.kt") && "/infra/routes/" in fil.path },
        )
    }

    @Test
    fun `route-buildere i test har ingen ReturnerRespons-overloads`() {
        RouteBuilderKontrakt.assertIngenReturnerResponsFunksjoner(
            Konsist.scopeFromTest(),
            builderFilPredikat = { fil -> fil.path.endsWith("Request.kt") && "/infra/routes/" in fil.path },
        )
    }

    @Test
    fun `route-buildere i test har ingen skjulte assertions`() {
        RouteBuilderKontrakt.assertIngenAssertionsIBuildere(
            Konsist.scopeFromTest(),
            builderFilPredikat = { fil -> fil.path.endsWith("Request.kt") && "/infra/routes/" in fil.path },
        )
    }

    /** Enmodul-repo: testens arbeidskatalog er repo-rota. */
    private fun repoRot(): Path = Path.of(System.getProperty("user.dir"))
}

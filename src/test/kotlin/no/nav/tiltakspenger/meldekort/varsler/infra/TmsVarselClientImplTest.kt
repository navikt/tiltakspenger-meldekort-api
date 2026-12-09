package no.nav.tiltakspenger.meldekort.varsler.infra

import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import no.nav.tiltakspenger.libs.common.FnrGenerator
import no.nav.tiltakspenger.libs.kafka.infra.Producer
import no.nav.tiltakspenger.meldekort.varsler.VarselId
import no.nav.tms.varsel.builder.BuilderEnvironment
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class TmsVarselClientImplTest {
    private val fnrGenerator = FnrGenerator()
    private val fnr = fnrGenerator.generer()
    private val zoneId = ZoneId.of("Europe/Oslo")

    private fun medBuilderEnvironment(block: () -> Unit) {
        BuilderEnvironment.extend(
            mapOf(
                "NAIS_CLUSTER_NAME" to "dev-gcp",
                "NAIS_NAMESPACE" to "tiltakspenger",
                "NAIS_APP_NAME" to "tiltakspenger-meldekort-api",
            ),
        )
        try {
            block()
        } finally {
            BuilderEnvironment.reset()
        }
    }

    @Test
    fun `setter ikke utsettSendingTil når null sendes inn`() = medBuilderEnvironment {
        val payloads = mutableListOf<String>()
        val client = nyClient(payloads)

        val varselId = VarselId.random()
        val metadata = client.byggVarsel(varselId, fnr, utsettSendingTil = null)
        client.sendVarsel(varselId, metadata)

        payloads shouldBe listOf(metadata.jsonRequest)
        metadata.jsonRequest.shouldNotContain("utsettSendingTil")
    }

    @Test
    fun `setter utsettSendingTil med Oslo-tidssone når tidspunkt er gitt`() = medBuilderEnvironment {
        val payloads = mutableListOf<String>()
        val client = nyClient(payloads)
        val tidspunkt = LocalDateTime.of(2025, 3, 10, 9, 0)
        val forventet = DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(tidspunkt.atZone(zoneId))

        val varselId = VarselId.random()
        val metadata = client.byggVarsel(varselId, fnr, utsettSendingTil = tidspunkt)
        client.sendVarsel(varselId, metadata)

        payloads shouldBe listOf(metadata.jsonRequest)
        metadata.jsonRequest.shouldContain("\"utsettSendingTil\":\"$forventet\"")
    }

    @Test
    fun `byggVarsel publiserer ikke noe på Kafka`() = medBuilderEnvironment {
        val payloads = mutableListOf<String>()
        val client = nyClient(payloads)

        client.byggVarsel(VarselId.random(), fnr, utsettSendingTil = null)

        payloads shouldBe emptyList()
    }

    private fun nyClient(payloads: MutableList<String>): TmsVarselClientImpl {
        val kafkaProducer = mockk<Producer<String, String>>()
        every { kafkaProducer.produce(any(), any(), capture(payloads)) } just runs

        return TmsVarselClientImpl(
            kafkaProducer = kafkaProducer,
            topicName = "topic",
            meldekortFrontendUrl = "https://www.nav.no/meldekort",
        )
    }
}

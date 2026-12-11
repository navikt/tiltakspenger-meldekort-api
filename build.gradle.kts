import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import kotlinx.kover.gradle.plugin.dsl.AggregationType
import kotlinx.kover.gradle.plugin.dsl.CoverageUnit

val mainClassFile = "no.nav.tiltakspenger.meldekort.infra.ApplicationKt"

val ktorVersion = "3.6.0"
val micrometerVersion = "1.17.1"
val jackson2Version = "2.22.4"
val lz4Version = "1.12.0"
val felleslibVersion = "0.0.20261211142253"
val kotestVersion = "6.2.4"
val kotlinxCoroutinesVersion = "1.11.0"
val tmsVarselBuilderVersion = "2.2.0"
val tmsMikrofrontendSelectorBuilderVersion = "3.0.0"
val testContainersVersion = "2.0.5"

fun isNonStable(version: String): Boolean {
    val stableKeyword = listOf("RELEASE", "FINAL", "GA").any { version.uppercase().contains(it) }
    val regex = "^[0-9,.v-]+(-r)?$".toRegex()
    val isStable = stableKeyword || regex.matches(version)
    return isStable.not()
}

// Låser sårbare avhengigheter som pluginene drar inn på buildscript-classpathen.
// Ingenting av det havner i imaget.
buildscript {
    dependencies {
        constraints {
            // Kover drar inn freemarker 2.3.32 med path traversal (CVE-2026-84939); fikset i 2.3.35.
            // Låsen fjernes når Kover drar freemarker 2.3.35 eller nyere.
            add("classpath", "org.freemarker:freemarker:2.3.35")
        }
    }
}

plugins {
    application
    // 2.4.10 deserialiserer build cache-oppføringer usikkert, som gir kodekjøring fra en forgiftet cache (CVE-2026-53914); fikset fra 2.4.20.
    kotlin("jvm") version "2.4.20"
    kotlin("plugin.serialization") version "2.4.20"
    id("com.diffplug.spotless") version "8.10.1"
    id("io.github.ben-manes.versions") version "0.61.0"
    id("org.jetbrains.kotlinx.kover") version "0.9.9"
}

repositories {
    mavenCentral()
    maven {
        url = uri("https://github-package-registry-mirror.gc.nav.no/cached/maven-release")
    }
}

application {
    mainClass.set(mainClassFile)
}

configurations.all {
    // ekskluder JUnit 4
    exclude(group = "junit", module = "junit")
}

dependencies {
    // <3
    implementation("io.arrow-kt:arrow-core:2.2.3")

    // Lås versjonene på alle Kotlin-komponenter til samme versjon
    implementation(platform("org.jetbrains.kotlin:kotlin-bom"))
    implementation(kotlin("stdlib"))

    // Lås alle io.netty:* til samme versjon. r2dbc-postgresql/reactor-netty (transitiv via
    // persistering-infrastruktur) drar inn netty 4.1.x, mens ktor-server-netty bruker 4.2.x.
    // Uten dette havner både netty-codec (4.1) og netty-codec-base (4.2) på classpath med
    // duplikate baseklasser (ByteToMessageDecoder m.fl.), som med `-cp lib/*` lastes i feil
    // rekkefølge og brekker HTTP-pipelinen.
    implementation(platform("io.netty:netty-bom:4.2.17.Final"))

    // Vår egen kode er på jackson3 (tools.jackson), men jackson 2 kommer inn transitivt via
    // tms-varsel/tms-mikrofrontend-selector og com.auth0-bibliotekene, som drar med seg
    // jackson-bom 2.21.3. Den har bl.a. to PolymorphicTypeValidator-omgåelser
    // (GHSA-rmj7-2vxq-3g9f, GHSA-j3rv-43j4-c7qm) og flere @JsonView/@JsonIgnore-bypass.
    // Vi styrer versjonen selv i stedet for å vente på at oppstrøms bumper - samme
    // versjon som `jackson2` i tiltakspenger-libs sin versjonskatalog.
    implementation(platform("com.fasterxml.jackson:jackson-bom:$jackson2Version"))

    constraints {
        // kafka-clients (via libs:kafka) drar inn lz4-java 1.10.2, der de native XXHash-
        // implementasjonene kan krasje JVM-en på ugyldige byte-intervaller (GHSA-xx22-p4ch-683r).
        // Transitiv-only, derfor constraint og ikke en deklarert avhengighet.
        implementation("at.yawk.lz4:lz4-java:$lz4Version")
        // kafka-clients 4.4.0 (via libs:kafka) drar inn snappy-java 1.1.10.7 med bufferoverflyt og tjenestenekt (CVE-2026-93451, CVE-2026-108106, CVE-2026-116590); fikset i 1.1.10.9.
        implementation("org.xerial.snappy:snappy-java:1.1.10.12")
        // `com.auth0:jwks-rsa` drar inn Guava 33.6.0, som allokerer ubegrenset minne ved Java-deserialisering (CVE-2026-102554); fikset i 33.7.2.
        // Samme versjon som plattform-BOM-en i tiltakspenger-libs styrer for flåten.
        implementation("com.google.guava:guava:33.7.2-jre")
    }

    implementation("ch.qos.logback:logback-classic:1.6.3")
    implementation("net.logstash.logback:logstash-logback-encoder:9.0")
    implementation("org.jetbrains:annotations:26.1.0")
    implementation("io.github.oshai:kotlin-logging-jvm:8.0.4")

    // Felles libs
    implementation("no.nav.tiltakspenger.libs:common:$felleslibVersion")
    implementation("no.nav.tiltakspenger.libs:jobber:$felleslibVersion")
    implementation("no.nav.tiltakspenger.libs:json:$felleslibVersion")
    implementation("no.nav.tiltakspenger.libs:kafka:$felleslibVersion")
    implementation("no.nav.tiltakspenger.libs:logging:$felleslibVersion")
    implementation("no.nav.tiltakspenger.libs:meldekort:${felleslibVersion}")
    implementation("no.nav.tiltakspenger.libs:meldekort-dtos:$felleslibVersion")
    implementation("no.nav.tiltakspenger.libs:periodisering:$felleslibVersion")
    implementation("no.nav.tiltakspenger.libs:persistering-infrastruktur:$felleslibVersion")
    implementation("no.nav.tiltakspenger.libs:persistering-domene:$felleslibVersion")
    implementation("no.nav.tiltakspenger.libs:texas:$felleslibVersion")
    implementation("no.nav.tiltakspenger.libs:httpklient-infrastruktur:$felleslibVersion")
    implementation("no.nav.tiltakspenger.libs:ktor-common:$felleslibVersion")

    implementation("no.nav.tms.varsel:kotlin-builder:$tmsVarselBuilderVersion")
    implementation("no.nav.tms.mikrofrontend.selector:builder:$tmsMikrofrontendSelectorBuilderVersion")

    // DB
    implementation("org.flywaydb:flyway-database-postgresql:13.11.1")
    implementation("com.zaxxer:HikariCP:7.1.0")
    implementation("org.postgresql:postgresql:42.7.13")
    implementation("com.github.seratch:kotliquery:1.9.1")

    // Http
    implementation("io.ktor:ktor-http:$ktorVersion")

    implementation("io.ktor:ktor-server-auth:$ktorVersion")
    implementation("io.ktor:ktor-server-call-id:$ktorVersion")
    implementation("io.ktor:ktor-server-call-logging:$ktorVersion")
    implementation("io.ktor:ktor-server-content-negotiation:$ktorVersion")
    implementation("io.ktor:ktor-server-core:$ktorVersion")
    implementation("io.ktor:ktor-server-cors:$ktorVersion")
    implementation("io.ktor:ktor-server-default-headers-jvm:$ktorVersion")
    implementation("io.ktor:ktor-server-host-common:$ktorVersion")
    implementation("io.ktor:ktor-server-metrics-micrometer:$ktorVersion")
    implementation("io.ktor:ktor-server-netty:$ktorVersion")
    implementation("io.ktor:ktor-server-status-pages:$ktorVersion")
    implementation("io.micrometer:micrometer-registry-prometheus:$micrometerVersion")

    implementation("io.ktor:ktor-utils:$ktorVersion")
    implementation("io.ktor:ktor-serialization-jackson3:$ktorVersion")

    // Auth
    api("com.auth0:java-jwt:4.6.0")
    api("com.auth0:jwks-rsa:0.24.1")

    // Test
    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.junit.jupiter:junit-jupiter-params")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")

    testImplementation("io.kotest:kotest-assertions-core:$kotestVersion")
    testImplementation("io.kotest:kotest-assertions-json:$kotestVersion")
    testImplementation("io.kotest:kotest-extensions:$kotestVersion")
    // Delte arkitekturregler; drar inn konsist transitivt (api-avhengighet).
    testImplementation("no.nav.tiltakspenger.libs:konsist-regler:$felleslibVersion")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:$kotlinxCoroutinesVersion")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-debug:$kotlinxCoroutinesVersion")

    testImplementation("io.ktor:ktor-server-test-host-jvm:$ktorVersion")
    testImplementation("io.ktor:ktor-server-core-jvm:$ktorVersion")
    testImplementation("io.ktor:ktor-server-content-negotiation-jvm:$ktorVersion")

    testImplementation("org.testcontainers:testcontainers:$testContainersVersion")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter:$testContainersVersion")
    testImplementation("org.testcontainers:testcontainers-postgresql:$testContainersVersion")

    // Starter lokal postgres for LokalMain; hører hjemme i test-sourcesettet sammen med den.
    testImplementation("no.nav.tiltakspenger.libs:lokal-oppstart:$felleslibVersion")
    testImplementation("no.nav.tiltakspenger.libs:test-common:$felleslibVersion")
    testImplementation(testFixtures("no.nav.tiltakspenger.libs:httpklient-infrastruktur:$felleslibVersion"))
    testImplementation(testFixtures("no.nav.tiltakspenger.libs:texas:$felleslibVersion"))
    testImplementation("no.nav.tiltakspenger.libs:ktor-test-common:$felleslibVersion")
    testImplementation("no.nav.tiltakspenger.libs:persistering-test-common:$felleslibVersion")

}

spotless {
    kotlin {
        ktlint()
            .editorConfigOverride(
                mapOf(
                    "ktlint_standard_max-line-length" to "off",
                    // Fjerner ubrukte importer automatisk i spotlessApply, og feiler i spotlessCheck.
                    // Eksplisitt aktivert fordi default code style (intellij_idea) deaktiverer den.
                    "ktlint_standard_no-unused-imports" to "enabled",
                    "ktlint_standard_function-signature" to "disabled",
                    "ktlint_standard_function-expression-body" to "disabled",
                ),
            )
    }
}

val klasserMedDekningskrav =
    listOf(
        "no.nav.tiltakspenger.meldekort.**.*PostgresRepo*",
        "no.nav.tiltakspenger.meldekort.arena.**",
        "no.nav.tiltakspenger.meldekort.journalføring.infra.DokarkivClientImpl",
        "no.nav.tiltakspenger.meldekort.journalføring.infra.PdfgenrsClientImpl",
        "no.nav.tiltakspenger.meldekort.bruker.**",
        "no.nav.tiltakspenger.meldekort.landingsside.**",
        "no.nav.tiltakspenger.meldekort.meldekortvedtak.**",
        "no.nav.tiltakspenger.meldekort.microfrontend.**",
        "no.nav.tiltakspenger.meldekort.mottak.**",
        "no.nav.tiltakspenger.meldekort.sak.**",
    )

kover {
    currentProject {
        instrumentation {
            // Instrumenter kun klassene dekningsgaten måler.
            // `*`-suffikset er påkrevd: eksakte klassenavn matcher ikke nøstede klasser og lambdaer (f.eks. DokarkivClientImpl$DokarkivResponse), som ellers mister dekning.
            includedClasses.addAll(klasserMedDekningskrav.map { "$it*" })
        }
    }
    reports {
        total {
            filters {
                includes {
                    classes(klasserMedDekningskrav)
                }
            }
            verify {
                onCheck = true
                rule("postgres repos, arena, bruker, landingsside, meldekortvedtak, microfrontend, mottak and sak packages have full line coverage") {
                    bound {
                        minValue = 100
                        coverageUnits = CoverageUnit.LINE
                        aggregationForGroup = AggregationType.COVERED_PERCENTAGE
                    }
                }
            }
        }
    }
}

tasks.named("koverXmlReport") {
    val xmlReport = layout.buildDirectory.file("reports/kover/report.xml")
    doLast {
        val xml = xmlReport.get().asFile
        val classCount = xml.readText().split("<class ").size - 1
        if (classCount == 0) throw GradleException("Kover report contains no classes — include filters likely stale")
    }
}

tasks {
    dependencyUpdates.configure {
        rejectVersionIf {
            isNonStable(candidate.version)
        }
    }

    kotlin {
        jvmToolchain(25)
        compilerOptions {
            freeCompilerArgs.add("-Xconsistent-data-class-copy-visibility")
            freeCompilerArgs.add("-Xwarning-level=IDENTITY_SENSITIVE_OPERATIONS_WITH_VALUE_TYPE:disabled")
        }
    }

    test {
        // JUnit 5-støtte
        useJUnitPlatform()
        // https://phauer.com/2018/best-practices-unit-testing-kotlin/
        systemProperty("junit.jupiter.testinstance.lifecycle.default", "per_class")
        systemProperty("junit.jupiter.execution.parallel.enabled", "true")
        systemProperty("junit.jupiter.execution.parallel.mode.default", "concurrent")
        systemProperty("junit.jupiter.execution.parallel.mode.classes.default", "concurrent")
        // Samme tidssone som i NAIS (TZ i Dockerfile), slik at tester fanger feil ved overgang mellom sommertid og normaltid.
        systemProperty("user.timezone", "Europe/Oslo")
        // https://github.com/mockito/mockito/issues/3037#issuecomment-1588199599
        jvmArgs("-XX:+EnableDynamicAgentLoading")
        jvmArgs("-ea")
        testLogging {
            // Vi logger bare feilede og hoppede tester når Gradle kjører.
            events("skipped", "failed")
            exceptionFormat = TestExceptionFormat.FULL
        }
    }

    register<Copy>("gitHooks") {
        group = "git hooks"
        description = "Installerer git-hooks fra .gitHooks/ til .git/hooks/."
        from(file(".gitHooks"))
        into(file(".git/hooks"))
        filePermissions { unix("rwxr-xr-x") }
    }
    // Kan stenges gracefully ned med:  pkill -TERM -f tiltakspenger.LokalMainKt
    register<JavaExec>("runLokalt") {
        group = "application"
        description = "Kjører LokalMain (test-source-settet) lokalt med postgres i docker og fakes."
        // LokalMain ligger i test-source-settet, så vi bruker test-runtime-classpath (ikke main).
        mainClass.set("no.nav.tiltakspenger.LokalMainKt")
        classpath = sourceSets["test"].runtimeClasspath
        standardInput = System.`in`
        // Graceful shutdown gir exit-kode fra signalet (SIGTERM=143, SIGINT/Ctrl+C=130). Det er normalt og skal ikke
        // markere tasken som FAILED. Vi godtar derfor disse, men lar ekte krasj (andre koder) fortsatt feile.
        isIgnoreExitValue = true
        val execResult = executionResult
        doLast {
            val exitValue = execResult.get().exitValue
            val gracefulShutdownKoder = setOf(0, 130, 143)
            if (exitValue !in gracefulShutdownKoder) {
                throw GradleException("runLokalt avsluttet med uventet exit-kode $exitValue.")
            }
        }
    }

    build {
        dependsOn("gitHooks")
    }

    register("verifyMainClassHasMain") {
        // Sikrer at klassen vi peker mainClass på faktisk har en `fun main()`,
        // slik at deploy-feil ala "Error: Main method not found" fanges opp i build, ikke i prod.
        // NB: Hele logikken må være inline i doLast for å være kompatibel med configuration cache
        // (kall til script-level funksjoner serialiserer en referanse til Gradle-scriptobjektet).
        val mainClass = mainClassFile
        val expectedPackage = mainClass.substringBeforeLast('.', missingDelimiterValue = "")
        val expectedSimpleName = mainClass.substringAfterLast('.')
        val packageDir = file("src/main/kotlin/${expectedPackage.replace('.', '/')}")
        doLast {
            if (!packageDir.isDirectory) {
                throw GradleException("Fant ikke pakke-mappa $packageDir for mainClass $mainClass.")
            }

            val jvmNameRegex = Regex("""@file:JvmName\(\s*"([^"]+)"\s*\)""")
            val mainFunRegex = Regex("""\bfun\s+main\s*\(""")

            val matchingFile = packageDir.listFiles { f -> f.isFile && f.extension == "kt" }
                .orEmpty()
                .firstOrNull { kt ->
                    val text = kt.readText()
                    if (!mainFunRegex.containsMatchIn(text)) return@firstOrNull false
                    val jvmName = jvmNameRegex.find(text)?.groupValues?.get(1)
                    val facadeName = jvmName ?: "${kt.nameWithoutExtension}Kt"
                    facadeName == expectedSimpleName
                }

            if (matchingFile == null) {
                throw GradleException(
                    "Fant ingen .kt-fil i $packageDir som inneholder `fun main(` og kompilerer til $mainClass. " +
                        "Forventet enten en fil ved navn ${expectedSimpleName.removeSuffix("Kt")}.kt " +
                        "(uten `@file:JvmName`) eller en fil med `@file:JvmName(\"$expectedSimpleName\")`. " +
                        "Dette ville feilet ved deploy.",
                )
            }
        }
    }

    named("classes") {
        dependsOn("verifyMainClassHasMain")
    }

    register("checkFlywayMigrationNames") {
        val migrationDir = project.file("src/main/resources/db/migration")
        doLast {
            val invalidFiles =
                migrationDir
                    .walk()
                    .filter { it.isFile && it.extension == "sql" }
                    .filterNot { it.name.matches(Regex("V[0-9]+__[\\w]+\\.sql")) }
                    .map { it.name }
                    .toList()

            if (invalidFiles.isNotEmpty()) {
                throw GradleException("Invalid migration filenames:\n${invalidFiles.joinToString("\n")}")
            } else {
                println("All migration filenames are valid.")
            }
        }
    }

    check {
        dependsOn("checkFlywayMigrationNames")
    }
}

// --- Ingen andre HTTP-klienter enn libs sin httpklient -------------------------
// Konsist-reglene (IngenAndreHttpKlienter) dekker det vi selv skriver og deklarerer.
// Denne dekker det siste hullet: en klient som kommer inn transitivt gjennom en annen
// avhengighet, uten at den står i noen import eller i denne fila.
//
// Ktor-klienten står bevisst IKKE på lista, og skal ikke legges til: `ktor-server-auth`
// eksponerer `ktor-client-core` som `api` (OAuth-provideren bruker den), så den ligger på
// både compile- og runtime-classpathen så lenge vi bruker ktor sin server-auth. Ktor-klienten
// håndheves derfor i kilden (konsist-regelen) og i byggfila, ikke her.
val verifiserHttpKlienter =
    tasks.register("verifiserHttpKlienter") {
        group = "verification"
        description = "Feiler hvis en annen HTTP-klient enn libs sin httpklient ligger på runtime-classpathen."
        // Lista ligger inne i tasken, ikke som script-val: configuration cache kan ikke
        // serialisere referanser til byggskript-objekter fanget i doLast.
        val forbudteHttpKlienter =
            listOf(
                "com.squareup.okhttp3",
                "com.squareup.retrofit2",
                "org.apache.httpcomponents",
                "com.github.kittinunf.fuel",
                "com.konghq:unirest",
                "io.vertx:vertx-web-client",
                "org.http4k:http4k-client",
                "io.github.openfeign",
            )
        val artefakter = configurations.named("runtimeClasspath").get().incoming.artifacts
        // Filene som input gir Gradle task-avhengighetene: uten dem kan ikke artefaktene slås opp
        // før jar-taskene til et inkludert bygg har kjørt (composite build mot libs).
        inputs.files(artefakter.artifactFiles).withPropertyName("runtimeClasspath")
        val runtimeKomponenter =
            artefakter.resolvedArtifacts
                .map { liste -> liste.map { artefakt -> artefakt.id.componentIdentifier.displayName } }
        doLast {
            val funn = runtimeKomponenter.get().filter { komponent -> forbudteHttpKlienter.any { it in komponent } }
            if (funn.isNotEmpty()) {
                throw GradleException(
                    "Andre HTTP-klienter enn libs sin httpklient på runtime-classpathen:\n" +
                        funn.distinct().sorted().joinToString("\n") { "- $it" },
                )
            }
        }
    }

tasks.named("check") { dependsOn(verifiserHttpKlienter) }

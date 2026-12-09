package no.nav.tiltakspenger.db

import org.junit.jupiter.api.parallel.ResourceLock

/**
 * Markerer en test som kjører med `runIsolated = true`, altså med eksklusiv tilgang til den isolerte databasen som tømmes før testen.
 *
 * Gir to garantier:
 * 1. JUnit kjører aldri to slike tester samtidig, via [ResourceLock].
 * 2. [TestDatabaseManager] håndhever det samme med en lås rundt den isolerte databasen, uavhengig av runner-konfigurasjon.
 *
 * Konvensjonen (alle `runIsolated = true`-tester skal ha annotasjonen og begrunnelse) håndheves av [no.nav.tiltakspenger.arkitektur.FellesArkitekturKonsistTest].
 */
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
@ResourceLock(ISOLATED_DATABASE_RESOURCE)
annotation class IsolatedDatabaseTest

const val ISOLATED_DATABASE_RESOURCE = "tiltakspenger.isolated-database"

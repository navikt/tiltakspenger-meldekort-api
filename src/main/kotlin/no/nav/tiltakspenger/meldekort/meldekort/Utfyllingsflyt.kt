package no.nav.tiltakspenger.meldekort.meldekort

/**
 * Hvilken utfyllingsflyt i meldekort-frontend bruker fylte ut meldekortet i.
 * Styrer hvilken versjon av brevet (PDF) som journalføres, slik at brevet gjengir det bruker faktisk så.
 */
enum class Utfyllingsflyt {
    /** Flyten med egne steg for fravær, lønn og oppmøte. */
    V1,

    /** Flyten der alle dagene fylles ut i ett steg. */
    V2,
}

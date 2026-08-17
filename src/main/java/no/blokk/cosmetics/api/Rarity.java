package no.blokk.cosmetics.api;

/**
 * Sjeldenhetsnivåene. Visningsnavn og farge ligger i messages.yml, ikke her —
 * enumet skal ikke måtte endres for å bytte en farge.
 */
public enum Rarity {
    VANLIG,
    SJELDEN,
    EPISK,
    LEGENDARISK
}

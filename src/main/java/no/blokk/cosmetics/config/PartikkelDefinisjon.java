package no.blokk.cosmetics.config;

/**
 * Ren beskrivelse av en partikkel, uten Bukkit-typer. Navnene valideres mot
 * Bukkit først i EffectFactory, slik at lasteren kan testes uten server.
 *
 * @param farge sekssifret hex, {@code "rainbow"}, eller null
 */
public record PartikkelDefinisjon(
        String partikkel,
        String farge,
        String tilFarge,
        double stoerrelse,
        String materiale,
        int antallPerPunkt,
        double offsetX,
        double offsetY,
        double offsetZ,
        double fart) {
}

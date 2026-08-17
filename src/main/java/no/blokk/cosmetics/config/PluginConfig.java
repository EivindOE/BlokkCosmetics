package no.blokk.cosmetics.config;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import org.bukkit.configuration.ConfigurationSection;

/**
 * Innstillinger fra config.yml, ferdig validert.
 *
 * <p>Alle verdier klemmes til forsvarlige grenser ved lasting framfor å bli
 * sjekket ved hver render. En feilskrevet config skal gi en dempet plugin, ikke
 * en server på kne.
 */
public record PluginConfig(
        Ytelse ytelse,
        long combatTagMillis,
        long treffCooldownMillis,
        boolean hvitliste,
        Set<String> verdener) {

    public record Ytelse(
            int ambientIntervalTicks,
            double synsavstand,
            double doedsavstand,
            int maksPunkterPerEffekt,
            int maksPunkterPerSekund,
            int maksSeerePerEffekt,
            int maksSeerePerBurst,
            double combatIntensitet) {

        public double synsavstandKvadrert() {
            return synsavstand * synsavstand;
        }

        public double doedsavstandKvadrert() {
            return doedsavstand * doedsavstand;
        }
    }

    public static PluginConfig fra(ConfigurationSection rot) {
        ConfigurationSection y = seksjon(rot, "performance");
        Ytelse ytelse = new Ytelse(
                Math.max(1, y.getInt("ambient-interval-ticks", 5)),
                Math.max(0.0, y.getDouble("view-distance", 32.0)),
                Math.max(0.0, y.getDouble("death-view-distance", 48.0)),
                Math.max(0, y.getInt("max-particles-per-effect", 12)),
                Math.max(0, y.getInt("max-particles-per-player-per-second", 80)),
                Math.max(1, y.getInt("max-viewers-per-effect", 8)),
                Math.max(1, y.getInt("max-viewers-per-burst", 16)),
                klem(y.getDouble("combat-intensity", 0.35), 0.0, 1.0));

        long combatTag = Math.max(0L,
                seksjon(rot, "combat").getLong("tag-duration-seconds", 10L)) * 1000L;
        long treff = Math.max(0L,
                seksjon(rot, "hit").getLong("cooldown-millis", 120L));

        ConfigurationSection w = seksjon(rot, "worlds");
        // Ukjent modus tolkes som svarteliste: en skrivefeil skal ikke skru av
        // kosmetikk i alle verdener.
        boolean hvitliste = "WHITELIST".equalsIgnoreCase(w.getString("mode", "BLACKLIST"));
        Set<String> verdener = new HashSet<>();
        for (String navn : w.getStringList("list")) {
            verdener.add(navn.toLowerCase(Locale.ROOT));
        }

        return new PluginConfig(ytelse, combatTag, treff, hvitliste, Set.copyOf(verdener));
    }

    public boolean verdenTillatt(String verdensnavn) {
        boolean oppfoert = verdener.contains(verdensnavn.toLowerCase(Locale.ROOT));
        return hvitliste ? oppfoert : !oppfoert;
    }

    private static ConfigurationSection seksjon(ConfigurationSection rot, String navn) {
        ConfigurationSection s = rot.getConfigurationSection(navn);
        return s != null ? s : rot.createSection(navn);
    }

    private static double klem(double verdi, double min, double maks) {
        return Math.max(min, Math.min(maks, verdi));
    }
}

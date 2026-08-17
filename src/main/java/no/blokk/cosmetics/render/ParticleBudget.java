package no.blokk.cosmetics.render;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongSupplier;

/**
 * Token bucket per spiller. Taket gjelder antall <em>genererte punkter</em> per
 * kilde-spiller per sekund, uavhengig av hvor mange som ser dem — seer-antallet
 * begrenses separat av {@code max-viewers-per-effect}.
 *
 * <p>Gjelder kun ambient. Treff har sin egen cooldown og død er sjelden nok i
 * seg selv; hadde de delt bøtte med ambient, kunne en travel ambient-effekt
 * sultet ut dødseffekten akkurat i sekundet den skulle vises.
 */
public final class ParticleBudget {

    private final int perSekund;
    private final LongSupplier klokke;
    private final Map<UUID, Boette> boetter = new HashMap<>();

    public ParticleBudget(int perSekund, LongSupplier klokke) {
        this.perSekund = Math.max(0, perSekund);
        this.klokke = klokke;
    }

    /** Returnerer hvor mange av de ønskede punktene som kan tegnes nå. */
    public int tillat(UUID id, int oensket) {
        if (oensket <= 0 || perSekund <= 0) {
            return 0;
        }
        long naa = klokke.getAsLong();
        Boette b = boetter.computeIfAbsent(id, ignorert -> new Boette(perSekund, naa));
        b.fyllPaa(naa, perSekund);

        int innvilget = (int) Math.min(oensket, Math.floor(b.tokens));
        b.tokens -= innvilget;
        return innvilget;
    }

    public void glem(UUID id) {
        boetter.remove(id);
    }

    private static final class Boette {
        private double tokens;
        private long sistFylt;

        private Boette(double tokens, long naa) {
            this.tokens = tokens;
            this.sistFylt = naa;
        }

        private void fyllPaa(long naa, int perSekund) {
            long gaatt = naa - sistFylt;
            if (gaatt <= 0) {
                return;
            }
            tokens = Math.min(perSekund, tokens + (gaatt / 1000.0) * perSekund);
            sistFylt = naa;
        }
    }
}

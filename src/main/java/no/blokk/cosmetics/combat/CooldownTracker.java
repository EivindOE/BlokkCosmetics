package no.blokk.cosmetics.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongSupplier;

/**
 * Sporer per-spiller cooldowns basert på veggklokke.
 *
 * <p>Brukes til to ting: combat-taggen som demper ambient-effekter, og
 * cooldownen som hindrer at høy CPS spammer treffeffekter. Formen er den
 * samme, så det er én klasse med to instanser.
 *
 * <p>Klokka injiseres slik at tidsavhengig oppførsel kan testes uten å sove.
 * Kun trådsikker for bruk fra hovedtråden, som er der alle kallere er.
 */
public final class CooldownTracker {

    private final long varighetMillis;
    private final LongSupplier klokke;
    private final Map<UUID, Long> utloeper = new HashMap<>();

    public CooldownTracker(long varighetMillis, LongSupplier klokke) {
        this.varighetMillis = varighetMillis;
        this.klokke = klokke;
    }

    /** Returnerer true og starter en ny cooldown hvis spilleren ikke er sperret. */
    public boolean proevBruk(UUID id) {
        if (erAktiv(id)) {
            return false;
        }
        forny(id);
        return true;
    }

    /** Setter eller forlenger cooldownen uten å spørre om lov. */
    public void forny(UUID id) {
        utloeper.put(id, klokke.getAsLong() + varighetMillis);
    }

    public boolean erAktiv(UUID id) {
        Long slutt = utloeper.get(id);
        return slutt != null && klokke.getAsLong() < slutt;
    }

    public void glem(UUID id) {
        utloeper.remove(id);
    }

    /** Fjerner utløpte oppføringer. Kalles periodisk så kartet ikke vokser i det uendelige. */
    public void ryddUtloepte() {
        long naa = klokke.getAsLong();
        utloeper.values().removeIf(slutt -> naa >= slutt);
    }

    /** Antall oppføringer som fortsatt holdes i minnet. Finnes for testbarhet. */
    public int stoerrelse() {
        return utloeper.size();
    }
}

package no.blokk.cosmetics.effect;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import no.blokk.cosmetics.api.CosmeticEffect;
import no.blokk.cosmetics.api.CosmeticType;

/**
 * Uforanderlig oppslag fra id til effekt.
 *
 * <p>Listene per kategori sorteres etter sjeldenhet og deretter id, slik at
 * menyen ser lik ut hver gang uavhengig av rekkefølgen i YAML.
 */
public final class CosmeticRegistry {

    private static final Comparator<CosmeticEffect> REKKEFOELGE =
            Comparator.comparing((CosmeticEffect e) -> e.rarity().ordinal())
                    .thenComparing(CosmeticEffect::id);

    private final Map<String, CosmeticEffect> perId = new LinkedHashMap<>();
    private final Map<CosmeticType, List<CosmeticEffect>> perType =
            new EnumMap<>(CosmeticType.class);

    public CosmeticRegistry(List<CosmeticEffect> effekter) {
        Map<CosmeticType, List<CosmeticEffect>> samlet = new EnumMap<>(CosmeticType.class);
        for (CosmeticType t : CosmeticType.values()) {
            samlet.put(t, new ArrayList<>());
        }
        for (CosmeticEffect e : effekter) {
            perId.put(e.id().toLowerCase(Locale.ROOT), e);
            samlet.get(e.type()).add(e);
        }
        for (CosmeticType t : CosmeticType.values()) {
            List<CosmeticEffect> liste = samlet.get(t);
            liste.sort(REKKEFOELGE);
            perType.put(t, List.copyOf(liste));
        }
    }

    public Optional<CosmeticEffect> finn(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(perId.get(id.toLowerCase(Locale.ROOT)));
    }

    public List<CosmeticEffect> avType(CosmeticType type) {
        return perType.getOrDefault(type, List.of());
    }

    public Set<String> alleIder() {
        return Set.copyOf(perId.keySet());
    }

    public int stoerrelse() {
        return perId.size();
    }
}

package no.blokk.cosmetics.config;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.api.Rarity;
import no.blokk.cosmetics.effect.BurstShape;
import no.blokk.cosmetics.effect.Pattern;
import org.bukkit.configuration.ConfigurationSection;

/**
 * Leser cosmetics.yml til rene definisjoner.
 *
 * <p>Én ødelagt oppføring skal aldri hindre resten i å laste — en skrivefeil i
 * kosmetikk nummer 40 skal ikke slå ut de 39 foran den. Feil samles opp og
 * returneres slik at kalleren kan logge dem samlet.
 *
 * <p>Rører kun {@code org.bukkit.configuration}, som er ren YAML uten server.
 */
public final class CosmeticLoader {

    private static final int STANDARD_ANTALL_AMBIENT = 6;
    private static final int STANDARD_ANTALL_BURST = 20;
    private static final double STANDARD_RADIUS = 1.0;
    private static final double STANDARD_STOERRELSE = 1.0;
    private static final int MAKS_ANTALL = 200;

    public record Resultat(List<EffectDefinition> definisjoner, List<String> feil) {
    }

    private CosmeticLoader() {
    }

    public static Resultat last(ConfigurationSection rot) {
        List<EffectDefinition> ut = new ArrayList<>();
        List<String> feil = new ArrayList<>();
        Set<String> sette = new HashSet<>();

        lesSeksjon(rot, "ambient", CosmeticType.AMBIENT, ut, feil, sette);
        lesSeksjon(rot, "hit", CosmeticType.HIT, ut, feil, sette);
        lesSeksjon(rot, "death", CosmeticType.DEATH, ut, feil, sette);

        return new Resultat(List.copyOf(ut), List.copyOf(feil));
    }

    private static void lesSeksjon(ConfigurationSection rot, String navn, CosmeticType type,
                                   List<EffectDefinition> ut, List<String> feil,
                                   Set<String> sette) {
        if (!rot.contains(navn)) {
            return;
        }
        ConfigurationSection seksjon = rot.getConfigurationSection(navn);
        if (seksjon == null) {
            feil.add("'" + navn + "' er ikke en gyldig seksjon, var en skalarverdi");
            return;
        }
        for (String id : seksjon.getKeys(false)) {
            ConfigurationSection s = seksjon.getConfigurationSection(id);
            if (s == null) {
                feil.add("'" + id + "' i " + navn + " er ikke en gyldig oppføring");
                continue;
            }
            if (!sette.add(id)) {
                feil.add("'" + id + "' i " + navn + " er en duplikat-id og ble hoppet over");
                continue;
            }
            try {
                ut.add(les(id, type, s));
            } catch (IllegalArgumentException e) {
                feil.add("'" + id + "' i " + navn + ": " + e.getMessage());
            }
        }
    }

    private static EffectDefinition les(String id, CosmeticType type, ConfigurationSection s) {
        String kosmetikkNavn = paakrevdTekst(s, "navn");
        Rarity rarity = tilEnum(Rarity.class, paakrevdTekst(s, "rarity"), "rarity");
        String ikon = paakrevdTekst(s, "ikon");

        Pattern moenster = null;
        BurstShape form = null;
        int antall;
        double radius = 0.0;
        String lyd = null;

        if (type == CosmeticType.AMBIENT) {
            moenster = tilEnum(Pattern.class, paakrevdTekst(s, "monster"), "monster");
            antall = positivtAntall(s, "punkter", STANDARD_ANTALL_AMBIENT);
        } else {
            form = tilEnum(BurstShape.class, paakrevdTekst(s, "form"), "form");
            antall = positivtAntall(s, "antall", STANDARD_ANTALL_BURST);
            radius = positivtDesimal(s, "radius", STANDARD_RADIUS);
            lyd = s.getString("lyd");
        }

        ConfigurationSection p = s.getConfigurationSection("partikkel");
        if (p == null) {
            throw new IllegalArgumentException("mangler 'partikkel'-seksjonen");
        }

        return new EffectDefinition(id, type, rarity, kosmetikkNavn, ikon,
                moenster, form, antall, radius, lyd, lesPartikkel(p));
    }

    private static PartikkelDefinisjon lesPartikkel(ConfigurationSection p) {
        String partikkel = paakrevdTekst(p, "particle");
        double[] offset = lesOffset(p);
        return new PartikkelDefinisjon(
                partikkel.toUpperCase(Locale.ROOT),
                p.getString("color"),
                p.getString("to-color"),
                positivtDesimal(p, "size", STANDARD_STOERRELSE),
                p.getString("material"),
                positivtAntall(p, "count", 1),
                offset[0],
                offset[1],
                offset[2],
                ikkeNegativtDesimal(p, "speed", 0.0));
    }

    private static String paakrevdTekst(ConfigurationSection s, String noekkel) {
        String verdi = s.getString(noekkel);
        if (verdi == null || verdi.isBlank()) {
            throw new IllegalArgumentException("mangler '" + noekkel + "'");
        }
        return verdi;
    }

    private static <E extends Enum<E>> E tilEnum(Class<E> type, String verdi, String felt) {
        try {
            return Enum.valueOf(type, verdi.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "'" + verdi + "' er ikke en gyldig " + felt);
        }
    }

    private static int positivtAntall(ConfigurationSection s, String noekkel, int standard) {
        if (!s.contains(noekkel)) {
            return standard;
        }
        if (!s.isInt(noekkel) && !s.isLong(noekkel)) {
            throw new IllegalArgumentException(
                    "'" + noekkel + "' må være et helt tall, var '" + s.get(noekkel) + "'");
        }
        int verdi = s.getInt(noekkel);
        if (verdi <= 0) {
            throw new IllegalArgumentException("'" + noekkel + "' må være positiv, var " + verdi);
        }
        if (verdi > MAKS_ANTALL) {
            throw new IllegalArgumentException(
                    "'" + noekkel + "' overstiger taket på " + MAKS_ANTALL + ", var " + verdi);
        }
        return verdi;
    }

    private static double positivtDesimal(ConfigurationSection s, String noekkel, double standard) {
        if (!s.contains(noekkel)) {
            return standard;
        }
        krevTall(s, noekkel);
        double verdi = s.getDouble(noekkel);
        if (verdi <= 0.0) {
            throw new IllegalArgumentException("'" + noekkel + "' må være positiv, var " + verdi);
        }
        return verdi;
    }

    private static double ikkeNegativtDesimal(ConfigurationSection s, String noekkel, double standard) {
        if (!s.contains(noekkel)) {
            return standard;
        }
        krevTall(s, noekkel);
        double verdi = s.getDouble(noekkel);
        if (verdi < 0.0) {
            throw new IllegalArgumentException("'" + noekkel + "' må være ikke-negativ, var " + verdi);
        }
        return verdi;
    }

    private static void krevTall(ConfigurationSection s, String noekkel) {
        if (!s.isInt(noekkel) && !s.isDouble(noekkel) && !s.isLong(noekkel)) {
            throw new IllegalArgumentException(
                    "'" + noekkel + "' må være et tall, var '" + s.get(noekkel) + "'");
        }
    }

    private static double[] lesOffset(ConfigurationSection p) {
        if (!p.contains("offset")) {
            return new double[]{0.0, 0.0, 0.0};
        }
        List<?> raa = p.getList("offset");
        if (raa == null || raa.size() != 3) {
            throw new IllegalArgumentException(
                    "'offset' må ha nøyaktig tre tall, hadde "
                            + (raa == null ? 0 : raa.size()));
        }
        double[] ut = new double[3];
        for (int i = 0; i < 3; i++) {
            if (!(raa.get(i) instanceof Number tall)) {
                throw new IllegalArgumentException(
                        "'offset'-element " + i + " er ikke et tall: '" + raa.get(i) + "'");
            }
            ut[i] = tall.doubleValue();
        }
        return ut;
    }
}

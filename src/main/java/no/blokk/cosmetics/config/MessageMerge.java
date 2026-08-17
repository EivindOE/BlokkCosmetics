package no.blokk.cosmetics.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Fletter standardmeldinger inn i en eksisterende messages.yml.
 *
 * <p>Brukerens verdier vinner alltid; kun nøkler som mangler legges til. Uten
 * dette ville hver nye funksjon gitt «manglende melding»-feil for alle som
 * hadde tilpasset fila si.
 *
 * <p>Bukkit-fri: opererer på vanlige kart.
 */
public final class MessageMerge {

    public record Resultat(Map<String, Object> flettet, List<String> lagtTil) {
    }

    private MessageMerge() {
    }

    public static Resultat flett(Map<String, Object> eksisterende, Map<String, Object> standard) {
        List<String> lagtTil = new ArrayList<>();
        Map<String, Object> flettet = flettInn(eksisterende, standard, "", lagtTil);
        return new Resultat(flettet, List.copyOf(lagtTil));
    }

    private static Map<String, Object> flettInn(Map<String, Object> eksisterende,
                                                Map<String, Object> standard,
                                                String sti,
                                                List<String> lagtTil) {
        Map<String, Object> ut = new LinkedHashMap<>(eksisterende);

        for (Map.Entry<String, Object> post : standard.entrySet()) {
            String noekkel = post.getKey();
            String fullSti = sti.isEmpty() ? noekkel : sti + "." + noekkel;
            Object standardVerdi = post.getValue();
            Object naavaerende = ut.get(noekkel);

            if (naavaerende == null) {
                ut.put(noekkel, standardVerdi);
                registrer(fullSti, standardVerdi, lagtTil);
            } else if (naavaerende instanceof Map<?, ?> a && standardVerdi instanceof Map<?, ?> b) {
                ut.put(noekkel, flettInn(tilKart(a), tilKart(b), fullSti, lagtTil));
            }
            // Ellers: brukeren har en verdi her. Den røres ikke, selv om typen
            // avviker fra standarden — det er deres valg.
        }
        return ut;
    }

    /** Registrerer en ny nøkkel, og alle bladene hvis den er en hel seksjon. */
    private static void registrer(String sti, Object verdi, List<String> lagtTil) {
        if (verdi instanceof Map<?, ?> m) {
            for (Map.Entry<String, Object> post : tilKart(m).entrySet()) {
                registrer(sti + "." + post.getKey(), post.getValue(), lagtTil);
            }
        } else {
            lagtTil.add(sti);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> tilKart(Map<?, ?> m) {
        return (Map<String, Object>) m;
    }
}

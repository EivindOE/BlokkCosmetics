package no.blokk.cosmetics.render;

import java.lang.reflect.Method;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.metadata.MetadataValue;

/**
 * Integrasjon mot PremiumVanish og SuperVanish.
 *
 * <p>En vanish'et spiller er usynlig for klienten, men ligger fortsatt i
 * {@code getNearbyPlayers}. Uten denne sjekken ville kosmetikken deres avslørt
 * dem — en usynlig admin med partikler rundt seg er ikke usynlig.
 *
 * <p>Bindes med refleksjon framfor en byggavhengighet: API-jaren skal ifølge
 * PremiumVanish aldri shades inn, og den er ikke pålitelig versjonert på
 * JitPack. {@link Method}-objektene slås opp én gang ved oppstart.
 */
public final class VanishService {

    private final Logger logg;
    private Method erUsynlig;
    private Method kanSeMetode;

    public VanishService(Logger logg) {
        this.logg = logg;
        bind();
    }

    private void bind() {
        if (Bukkit.getPluginManager().getPlugin("PremiumVanish") == null
                && Bukkit.getPluginManager().getPlugin("SuperVanish") == null) {
            logg.info("PremiumVanish ikke funnet. Bruker metadata-fallback for vanish.");
            return;
        }
        try {
            Class<?> api = Class.forName("de.myzelyam.api.vanish.VanishAPI");
            erUsynlig = api.getMethod("isInvisible", Player.class);
            kanSeMetode = api.getMethod("canSee", Player.class, Player.class);
            logg.info("Koblet mot PremiumVanish-API-et.");
        } catch (ReflectiveOperationException e) {
            // Ikke fatalt: metadata-fallbacken dekker det viktigste tilfellet.
            logg.log(Level.WARNING,
                    "Fant PremiumVanish, men ikke API-et. Bruker metadata-fallback.", e);
            erUsynlig = null;
            kanSeMetode = null;
        }
    }

    /** True hvis API-et er koblet opp. Kun til logging og manuell verifisering. */
    public boolean aktiv() {
        return erUsynlig != null;
    }

    /**
     * Er spilleren skjult? Faller tilbake på {@code vanished}-metadataen, som
     * PremiumVanish, SuperVanish og EssentialsX alle setter.
     */
    // Metadata-systemet er utfaset i Paper, men "vanished"-nøkkelen er den
    // eneste konvensjonen vanish-plugins deler. Vi leser den, vi skriver den
    // ikke, og et bytte til PersistentDataContainer ville ikke hjulpet siden
    // ingen av dem skriver dit.
    @SuppressWarnings("deprecation")
    public boolean erSkjult(Player spiller) {
        if (erUsynlig != null) {
            try {
                return (boolean) erUsynlig.invoke(null, spiller);
            } catch (ReflectiveOperationException e) {
                // Ikke logg per kall: dette skjer i render-løkka.
                erUsynlig = null;
            }
        }
        for (MetadataValue verdi : spiller.getMetadata("vanished")) {
            if (verdi.asBoolean()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Får {@code seer} lov til å se {@code kilde}? Kalles kun når kilden faktisk
     * er skjult, så refleksjonen koster ingenting i normal drift.
     *
     * <p>Uten API-et er svaret nei for alle andre enn spilleren selv — det er
     * den trygge tolkningen, siden å gjette feil her lekker en vanish.
     */
    public boolean kanSe(Player seer, Player kilde) {
        if (seer.equals(kilde)) {
            return true;
        }
        if (kanSeMetode != null) {
            try {
                return (boolean) kanSeMetode.invoke(null, seer, kilde);
            } catch (ReflectiveOperationException e) {
                kanSeMetode = null;
            }
        }
        // Uten API-et vet vi ikke hvem som har lov til å se en skjult spiller.
        // Da skjuler vi kosmetikken for alle andre: å gjette feil her avslører
        // posisjonen til en vanish'et moderator, og det er en langt verre feil
        // enn at to moderatorer ikke ser hverandres partikler.
        return false;
    }
}

package no.blokk.cosmetics.config;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import no.blokk.cosmetics.api.Rarity;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

/**
 * All spillervendt tekst.
 *
 * <p>Fila auto-oppgraderes ved oppstart: nøkler som er kommet til i en ny
 * versjon fylles inn med standardverdi, mens alt brukeren har endret står
 * urørt. Uten dette ville hver nye funksjon gitt «manglende melding»-feil for
 * alle som har tilpasset fila si.
 */
public final class Messages {

    private static final String FILNAVN = "messages.yml";
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final YamlConfiguration data;
    private final Component prefiks;

    private Messages(YamlConfiguration data) {
        this.data = data;
        this.prefiks = MM.deserialize(data.getString("prefix", ""));
    }

    public static Messages last(Plugin plugin) {
        File fil = new File(plugin.getDataFolder(), FILNAVN);
        YamlConfiguration standard = standardFraJar(plugin);

        YamlConfiguration eksisterende = fil.exists()
                ? YamlConfiguration.loadConfiguration(fil)
                : new YamlConfiguration();

        MessageMerge.Resultat resultat =
                MessageMerge.flett(tilKart(eksisterende), tilKart(standard));

        YamlConfiguration flettet = new YamlConfiguration();
        for (Map.Entry<String, Object> post : resultat.flettet().entrySet()) {
            flettet.set(post.getKey(), post.getValue());
        }

        if (!resultat.lagtTil().isEmpty() || !fil.exists()) {
            try {
                if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
                    throw new IOException("kunne ikke opprette " + plugin.getDataFolder());
                }
                flettet.save(fil);
                if (!resultat.lagtTil().isEmpty()) {
                    plugin.getLogger().info("La til " + resultat.lagtTil().size()
                            + " nye meldingsnøkler i " + FILNAVN);
                }
            } catch (IOException e) {
                plugin.getLogger().log(Level.WARNING,
                        "Kunne ikke lagre " + FILNAVN + ". Kjører videre fra minnet.", e);
            }
        }

        return new Messages(flettet);
    }

    private static YamlConfiguration standardFraJar(Plugin plugin) {
        InputStream stroem = plugin.getResource(FILNAVN);
        if (stroem == null) {
            throw new IllegalStateException(FILNAVN + " mangler i jar-en");
        }
        try (InputStreamReader leser = new InputStreamReader(stroem, StandardCharsets.UTF_8)) {
            return YamlConfiguration.loadConfiguration(leser);
        } catch (IOException e) {
            throw new IllegalStateException("kunne ikke lese standard " + FILNAVN, e);
        }
    }

    private static Map<String, Object> tilKart(ConfigurationSection seksjon) {
        Map<String, Object> ut = new LinkedHashMap<>();
        for (String noekkel : seksjon.getKeys(false)) {
            Object verdi = seksjon.get(noekkel);
            ut.put(noekkel, verdi instanceof ConfigurationSection under
                    ? tilKart(under)
                    : verdi);
        }
        return ut;
    }

    public Component hent(String noekkel, TagResolver... erstatninger) {
        String raa = data.getString(noekkel);
        if (raa == null) {
            // Synlig framfor stille: en manglende nøkkel skal oppdages, ikke skjules.
            return Component.text("<mangler melding: " + noekkel + ">");
        }
        TagResolver[] alle = new TagResolver[erstatninger.length + 1];
        alle[0] = TagResolver.resolver("prefix", Tag.selfClosingInserting(prefiks));
        System.arraycopy(erstatninger, 0, alle, 1, erstatninger.length);
        return MM.deserialize(raa, TagResolver.resolver(alle));
    }

    public Component rarityNavn(Rarity rarity) {
        String noekkel = "rarity." + rarity.name();
        String farge = data.getString(noekkel + ".farge", "<gray>");
        String navn = data.getString(noekkel + ".navn", rarity.name().toLowerCase(Locale.ROOT));
        return MM.deserialize(farge + navn);
    }

    public void send(CommandSender mottaker, String noekkel, TagResolver... erstatninger) {
        mottaker.sendMessage(hent(noekkel, erstatninger));
    }

    public static TagResolver plassholder(String navn, String verdi) {
        return TagResolver.resolver(navn, Tag.preProcessParsed(verdi));
    }

    public static TagResolver plassholder(String navn, Component verdi) {
        return TagResolver.resolver(navn, Tag.selfClosingInserting(verdi));
    }
}

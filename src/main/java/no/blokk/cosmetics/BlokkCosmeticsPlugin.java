package no.blokk.cosmetics;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

public final class BlokkCosmeticsPlugin extends JavaPlugin {

    /** Laveste serverversjon vi kompilerer mot. */
    private static final int MIN_MAJOR = 26;
    private static final int MIN_MINOR = 2;

    @Override
    public void onEnable() {
        if (!erStoetteVersjon()) {
            getLogger().severe("BlokkCosmetics krever Paper "
                    + MIN_MAJOR + "." + MIN_MINOR + " eller nyere. Fant "
                    + Bukkit.getMinecraftVersion() + ". Deaktiverer.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        getLogger().info("BlokkCosmetics aktivert.");
    }

    @Override
    public void onDisable() {
        getLogger().info("BlokkCosmetics deaktivert.");
    }

    private boolean erStoetteVersjon() {
        String[] deler = Bukkit.getMinecraftVersion().split("\\.");
        try {
            int major = Integer.parseInt(deler[0]);
            int minor = deler.length > 1 ? Integer.parseInt(deler[1]) : 0;
            return major > MIN_MAJOR || (major == MIN_MAJOR && minor >= MIN_MINOR);
        } catch (NumberFormatException e) {
            // Ukjent versjonsformat: la pluginen starte framfor å blokkere en server
            // på grunn av et versjonsnavn vi ikke forutså.
            getLogger().warning("Kunne ikke tolke serverversjon '"
                    + Bukkit.getMinecraftVersion() + "'. Fortsetter.");
            return true;
        }
    }
}

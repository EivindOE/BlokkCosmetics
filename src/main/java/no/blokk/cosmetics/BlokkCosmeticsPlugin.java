package no.blokk.cosmetics;

import org.bukkit.plugin.java.JavaPlugin;

public final class BlokkCosmeticsPlugin extends JavaPlugin {

    @Override
    public void onEnable() {
        getLogger().info("BlokkCosmetics aktivert.");
    }

    @Override
    public void onDisable() {
        getLogger().info("BlokkCosmetics deaktivert.");
    }
}

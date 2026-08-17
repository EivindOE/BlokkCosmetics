package no.blokk.cosmetics.player;

import java.util.Locale;
import no.blokk.cosmetics.api.CosmeticEffect;
import no.blokk.cosmetics.effect.CosmeticRegistry;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;

/**
 * Opplåsning er utelukkende permissions. Det finnes ingen unlocks-tabell —
 * Kosmetikkkista vil tildele tilgang via LuckPerms og rører aldri databasen vår.
 *
 * <p>Permissions registreres dynamisk fra katalogen, slik at LuckPerms kan
 * tab-complete dem.
 */
public final class UnlockService {

    public static final String PREFIKS = "blokkcosmetics.cosmetic.";
    public static final String WILDCARD = PREFIKS + "*";

    private final CosmeticRegistry register;

    public UnlockService(CosmeticRegistry register) {
        this.register = register;
    }

    public static String permissionFor(String id) {
        return PREFIKS + id.toLowerCase(Locale.ROOT);
    }

    public boolean harLaastOpp(Player spiller, CosmeticEffect effekt) {
        return spiller.hasPermission(WILDCARD)
                || spiller.hasPermission(permissionFor(effekt.id()));
    }

    /** Registrerer én permission per kosmetikk. Kalles ved oppstart og reload. */
    public void registrerPermissions() {
        var sjef = Bukkit.getPluginManager();
        for (String id : register.alleIder()) {
            String navn = permissionFor(id);
            if (sjef.getPermission(navn) == null) {
                sjef.addPermission(new Permission(navn,
                        "Låser opp kosmetikken " + id, PermissionDefault.FALSE));
            }
        }
        if (sjef.getPermission(WILDCARD) == null) {
            sjef.addPermission(new Permission(WILDCARD,
                    "Låser opp all kosmetikk", PermissionDefault.OP));
        }
    }

    /** Fjerner registrerte permissions. Kalles før reload så gamle id-er ikke henger igjen. */
    public void avregistrerPermissions() {
        var sjef = Bukkit.getPluginManager();
        for (String id : register.alleIder()) {
            sjef.removePermission(permissionFor(id));
        }
    }
}

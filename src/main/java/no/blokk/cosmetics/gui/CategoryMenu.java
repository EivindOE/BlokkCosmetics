package no.blokk.cosmetics.gui;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import no.blokk.cosmetics.api.CosmeticEffect;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.config.Messages;
import no.blokk.cosmetics.effect.CosmeticRegistry;
import no.blokk.cosmetics.player.ProfileManager;
import no.blokk.cosmetics.player.UnlockService;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/** Paginert liste over kosmetikk i én kategori. */
public final class CategoryMenu {

    static final int PER_SIDE = 45;
    static final int SLOT_FORRIGE = 48;
    static final int SLOT_FJERN = 49;
    static final int SLOT_TILBAKE = 50;
    static final int SLOT_NESTE = 52;

    private final CosmeticRegistry register;
    private final ProfileManager profiler;
    private final UnlockService opplaasing;
    private final Messages meldinger;

    public CategoryMenu(CosmeticRegistry register, ProfileManager profiler,
                        UnlockService opplaasing, Messages meldinger) {
        this.register = register;
        this.profiler = profiler;
        this.opplaasing = opplaasing;
        this.meldinger = meldinger;
    }

    public void aapne(Player spiller, CosmeticType type, int side) {
        List<CosmeticEffect> alle = register.avType(type);
        int sider = Math.max(1, (alle.size() + PER_SIDE - 1) / PER_SIDE);
        int trygg = Math.max(0, Math.min(side, sider - 1));

        CosmeticMenuHolder holder = new CosmeticMenuHolder(type, trygg);
        Inventory meny = Bukkit.createInventory(
                holder, 54,
                meldinger.hent("gui.kategori-tittel-" + type.name().toLowerCase()));
        holder.settBeholdning(meny);

        String valgt = profiler.hent(spiller.getUniqueId()).valg(type).orElse(null);

        int fra = trygg * PER_SIDE;
        int til = Math.min(fra + PER_SIDE, alle.size());
        for (int i = fra; i < til; i++) {
            meny.setItem(i - fra, item(spiller, alle.get(i), valgt));
        }

        meny.setItem(SLOT_FJERN, enkelKnapp(Material.BARRIER, "gui.fjern-valg"));
        meny.setItem(SLOT_TILBAKE, enkelKnapp(Material.ARROW, "gui.tilbake"));
        if (trygg > 0) {
            meny.setItem(SLOT_FORRIGE, enkelKnapp(Material.SPECTRAL_ARROW, "gui.forrige-side"));
        }
        if (trygg < sider - 1) {
            meny.setItem(SLOT_NESTE, enkelKnapp(Material.SPECTRAL_ARROW, "gui.neste-side"));
        }

        spiller.openInventory(meny);
    }

    private ItemStack item(Player spiller, CosmeticEffect effekt, String valgt) {
        boolean laastOpp = opplaasing.harLaastOpp(spiller, effekt);
        boolean erValgt = effekt.id().equals(valgt);

        ItemStack item = new ItemStack(laastOpp ? effekt.ikon() : Material.GRAY_DYE);
        item.editMeta(meta -> {
            meta.displayName(MainMenu.uKursiv(effekt.visningsnavn()));

            List<Component> lore = new ArrayList<>();
            lore.add(MainMenu.uKursiv(meldinger.hent("gui.sjeldenhet",
                    Messages.plassholder("rarity", meldinger.rarityNavn(effekt.rarity())))));
            lore.add(Component.empty());
            if (!laastOpp) {
                lore.add(MainMenu.uKursiv(meldinger.hent("gui.ikke-laast-opp")));
                lore.add(MainMenu.uKursiv(meldinger.hent("gui.ikke-laast-opp-hint")));
            } else if (erValgt) {
                lore.add(MainMenu.uKursiv(meldinger.hent("gui.valgt")));
            } else {
                lore.add(MainMenu.uKursiv(meldinger.hent("gui.laast-opp")));
            }
            meta.lore(lore);

            if (erValgt) {
                meta.setEnchantmentGlintOverride(true);
            }
        });
        return item;
    }

    private ItemStack enkelKnapp(Material materiale, String noekkel) {
        ItemStack item = new ItemStack(materiale);
        item.editMeta(meta -> meta.displayName(MainMenu.uKursiv(meldinger.hent(noekkel))));
        return item;
    }
}

package no.blokk.cosmetics.gui;

import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.config.Messages;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/** Hovedmenyen: tre knapper, én per kategori. */
public final class MainMenu {

    static final int SLOT_AMBIENT = 11;
    static final int SLOT_HIT = 13;
    static final int SLOT_DEATH = 15;

    private final Messages meldinger;

    public MainMenu(Messages meldinger) {
        this.meldinger = meldinger;
    }

    public void aapne(Player spiller) {
        CosmeticMenuHolder holder = new CosmeticMenuHolder(null, 0);
        Inventory meny = Bukkit.createInventory(
                holder, 27,
                meldinger.hent("gui.hovedmeny-tittel"));
        holder.settBeholdning(meny);

        meny.setItem(SLOT_AMBIENT, knapp(Material.BLAZE_POWDER,
                "gui.knapp-partikler", "gui.knapp-partikler-info"));
        meny.setItem(SLOT_HIT, knapp(Material.IRON_SWORD,
                "gui.knapp-treff", "gui.knapp-treff-info"));
        meny.setItem(SLOT_DEATH, knapp(Material.WITHER_SKELETON_SKULL,
                "gui.knapp-doed", "gui.knapp-doed-info"));

        spiller.openInventory(meny);
    }

    static CosmeticType typeForSlot(int slot) {
        return switch (slot) {
            case SLOT_AMBIENT -> CosmeticType.AMBIENT;
            case SLOT_HIT -> CosmeticType.HIT;
            case SLOT_DEATH -> CosmeticType.DEATH;
            default -> null;
        };
    }

    private ItemStack knapp(Material materiale, String navnNoekkel, String infoNoekkel) {
        ItemStack item = new ItemStack(materiale);
        item.editMeta(meta -> {
            meta.displayName(uKursiv(meldinger.hent(navnNoekkel)));
            meta.lore(List.of(uKursiv(meldinger.hent(infoNoekkel))));
        });
        return item;
    }

    /** Minecraft kursiverer item-navn som standard. Det ser rotete ut i en meny. */
    static Component uKursiv(Component c) {
        return c.decoration(TextDecoration.ITALIC, false);
    }
}

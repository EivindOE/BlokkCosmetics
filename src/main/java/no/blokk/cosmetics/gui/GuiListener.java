package no.blokk.cosmetics.gui;

import no.blokk.cosmetics.api.CosmeticEffect;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.config.Messages;
import no.blokk.cosmetics.effect.CosmeticRegistry;
import no.blokk.cosmetics.player.PlayerCosmeticProfile;
import no.blokk.cosmetics.player.ProfileManager;
import no.blokk.cosmetics.player.UnlockService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.InventoryHolder;

/** Klikkhåndtering for begge menyene. */
public final class GuiListener implements Listener {

    private final CosmeticRegistry register;
    private final ProfileManager profiler;
    private final UnlockService opplaasing;
    private final Messages meldinger;
    private final MainMenu hovedmeny;
    private final CategoryMenu kategorimeny;

    public GuiListener(CosmeticRegistry register, ProfileManager profiler,
                       UnlockService opplaasing, Messages meldinger,
                       MainMenu hovedmeny, CategoryMenu kategorimeny) {
        this.register = register;
        this.profiler = profiler;
        this.opplaasing = opplaasing;
        this.meldinger = meldinger;
        this.hovedmeny = hovedmeny;
        this.kategorimeny = kategorimeny;
    }

    @EventHandler
    public void paaKlikk(InventoryClickEvent event) {
        InventoryHolder eier = event.getInventory().getHolder();
        if (!(eier instanceof CosmeticMenuHolder holder)
                || !(event.getWhoClicked() instanceof Player spiller)) {
            return;
        }

        // Avbryt uansett hva som klikkes, også utenfor menyen — ellers kan
        // spilleren shift-klikke items inn i den.
        event.setCancelled(true);
        if (!event.getInventory().equals(event.getClickedInventory())) {
            return;
        }

        if (holder.type() == null) {
            CosmeticType valgt = MainMenu.typeForSlot(event.getSlot());
            if (valgt != null) {
                kategorimeny.aapne(spiller, valgt, 0);
            }
            return;
        }

        switch (event.getSlot()) {
            case CategoryMenu.SLOT_TILBAKE -> hovedmeny.aapne(spiller);
            case CategoryMenu.SLOT_FORRIGE ->
                    kategorimeny.aapne(spiller, holder.type(), holder.side() - 1);
            case CategoryMenu.SLOT_NESTE ->
                    kategorimeny.aapne(spiller, holder.type(), holder.side() + 1);
            case CategoryMenu.SLOT_FJERN -> fjern(spiller, holder);
            default -> velg(spiller, holder, event.getSlot());
        }
    }

    @EventHandler
    public void paaDra(InventoryDragEvent event) {
        if (!(event.getInventory().getHolder() instanceof CosmeticMenuHolder)) {
            return;
        }
        // Rå slot-numre under toppbeholdningens størrelse ligger i menyen vår.
        // Et drag utelukkende i spillerens egen beholdning skal fortsatt fungere.
        int oevreStoerrelse = event.getView().getTopInventory().getSize();
        for (int raaSlot : event.getRawSlots()) {
            if (raaSlot < oevreStoerrelse) {
                event.setCancelled(true);
                return;
            }
        }
    }

    private void fjern(Player spiller, CosmeticMenuHolder holder) {
        PlayerCosmeticProfile profil = profiler.hent(spiller.getUniqueId());
        profil.fjern(holder.type());
        profiler.lagre(spiller.getUniqueId());
        meldinger.send(spiller, "kommando.fjernet");
        kategorimeny.aapne(spiller, holder.type(), holder.side());
    }

    private void velg(Player spiller, CosmeticMenuHolder holder, int slot) {
        if (slot < 0 || slot >= CategoryMenu.PER_SIDE) {
            return;
        }
        int indeks = holder.side() * CategoryMenu.PER_SIDE + slot;
        var liste = register.avType(holder.type());
        if (indeks >= liste.size()) {
            return;
        }

        CosmeticEffect effekt = liste.get(indeks);
        if (!opplaasing.harLaastOpp(spiller, effekt)) {
            meldinger.send(spiller, "kommando.mangler-tilgang");
            return;
        }

        profiler.hent(spiller.getUniqueId()).velg(holder.type(), effekt.id());
        profiler.lagre(spiller.getUniqueId());
        meldinger.send(spiller, "kommando.valgt",
                Messages.plassholder("kosmetikk", effekt.visningsnavn()));
        kategorimeny.aapne(spiller, holder.type(), holder.side());
    }
}

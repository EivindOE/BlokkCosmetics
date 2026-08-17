package no.blokk.cosmetics.gui;

import no.blokk.cosmetics.api.CosmeticType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

/**
 * Markerer en beholdning som vår.
 *
 * <p>Alternativet — å sammenligne tittelstrenger — går i stykker så snart noen
 * redigerer messages.yml, og kan i verste fall la oss avbryte klikk i andre
 * plugins sine menyer.
 */
public final class CosmeticMenuHolder implements InventoryHolder {

    private final CosmeticType type;
    private final int side;
    private Inventory beholdning;

    public CosmeticMenuHolder(CosmeticType type, int side) {
        this.type = type;
        this.side = side;
    }

    /** null for hovedmenyen, ellers kategorien som vises. */
    public CosmeticType type() {
        return type;
    }

    public int side() {
        return side;
    }

    /**
     * Bukkit krever at holderen kan oppgi beholdningen sin. Vi setter den rett
     * etter at beholdningen er opprettet, siden createInventory tar holderen
     * som argument og rekkefølgen dermed er gitt.
     */
    void settBeholdning(Inventory beholdning) {
        this.beholdning = beholdning;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return beholdning;
    }
}

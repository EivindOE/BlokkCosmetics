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
 *
 * @param type null for hovedmenyen, ellers kategorien som vises
 */
public record CosmeticMenuHolder(CosmeticType type, int side) implements InventoryHolder {

    @Override
    public @NotNull Inventory getInventory() {
        // Bukkit krever metoden, men vi slår alltid opp beholdningen fra eventet.
        throw new UnsupportedOperationException();
    }
}

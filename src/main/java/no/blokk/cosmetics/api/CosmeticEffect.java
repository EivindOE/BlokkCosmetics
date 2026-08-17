package no.blokk.cosmetics.api;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;

/**
 * En kosmetikk. Det finnes nøyaktig to implementasjoner — AmbientEffect og
 * BurstEffect — fordi kosmetikk beskrives som data, ikke som klasser.
 */
public interface CosmeticEffect {

    String id();

    CosmeticType type();

    Rarity rarity();

    Component visningsnavn();

    /** Ikonet i menyen. */
    Material ikon();

    void spill(EffectContext kontekst);
}

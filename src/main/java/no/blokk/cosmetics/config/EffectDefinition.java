package no.blokk.cosmetics.config;

import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.api.Rarity;
import no.blokk.cosmetics.effect.BurstShape;
import no.blokk.cosmetics.effect.Pattern;

/**
 * En kosmetikk slik den står i cosmetics.yml.
 *
 * <p>{@code moenster} er satt og {@code form} er null for AMBIENT; motsatt for
 * HIT og DEATH. {@code radius} og {@code lyd} brukes kun av HIT og DEATH.
 */
public record EffectDefinition(
        String id,
        CosmeticType type,
        Rarity rarity,
        String navn,
        String ikon,
        Pattern moenster,
        BurstShape form,
        int antall,
        double radius,
        String lyd,
        PartikkelDefinisjon partikkel) {
}

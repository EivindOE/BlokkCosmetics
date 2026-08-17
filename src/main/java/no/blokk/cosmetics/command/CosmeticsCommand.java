package no.blokk.cosmetics.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.util.List;
import no.blokk.cosmetics.BlokkCosmeticsPlugin;
import no.blokk.cosmetics.api.CosmeticEffect;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.config.Messages;
import no.blokk.cosmetics.player.PlayerCosmeticProfile;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** Registrerer /kosmetikk via Brigadier. */
public final class CosmeticsCommand {

    private static final String PERM_BRUK = "blokkcosmetics.bruk";
    private static final String PERM_ADMIN = "blokkcosmetics.admin";

    private CosmeticsCommand() {
    }

    public static void registrer(BlokkCosmeticsPlugin plugin) {
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
                event.registrar().register(
                        bygg(plugin),
                        "Åpner kosmetikkmenyen",
                        List.of("cosmetics")));
    }

    private static com.mojang.brigadier.tree.LiteralCommandNode<CommandSourceStack> bygg(
            BlokkCosmeticsPlugin plugin) {

        return Commands.literal("kosmetikk")
                .requires(kilde -> kilde.getSender().hasPermission(PERM_BRUK))
                .executes(ctx -> aapneMeny(plugin, ctx))
                .then(Commands.literal("skjul")
                        .executes(ctx -> vekselSkjul(plugin, ctx)))
                .then(Commands.literal("reload")
                        .requires(kilde -> kilde.getSender().hasPermission(PERM_ADMIN))
                        .executes(ctx -> reload(plugin, ctx)))
                .then(Commands.literal("set")
                        .requires(kilde -> kilde.getSender().hasPermission(PERM_ADMIN))
                        .then(Commands.argument("spiller", ArgumentTypes.player())
                                .then(Commands.argument("id", StringArgumentType.word())
                                        .suggests(forslag(plugin))
                                        .executes(ctx -> sett(plugin, ctx)))))
                .then(Commands.literal("clear")
                        .requires(kilde -> kilde.getSender().hasPermission(PERM_ADMIN))
                        .then(Commands.argument("spiller", ArgumentTypes.player())
                                .executes(ctx -> toem(plugin, ctx))))
                .build();
    }

    private static SuggestionProvider<CommandSourceStack> forslag(BlokkCosmeticsPlugin plugin) {
        return (ctx, bygger) -> {
            String skrevet = bygger.getRemainingLowerCase();
            for (String id : plugin.register().alleIder()) {
                if (id.startsWith(skrevet)) {
                    bygger.suggest(id);
                }
            }
            return bygger.buildFuture();
        };
    }

    private static int aapneMeny(BlokkCosmeticsPlugin plugin,
                                 CommandContext<CommandSourceStack> ctx) {
        if (!(ctx.getSource().getSender() instanceof Player spiller)) {
            plugin.meldinger().send(ctx.getSource().getSender(), "kommando.kun-spillere");
            return 0;
        }
        plugin.hovedmeny().aapne(spiller);
        return 1;
    }

    private static int vekselSkjul(BlokkCosmeticsPlugin plugin,
                                   CommandContext<CommandSourceStack> ctx) {
        if (!(ctx.getSource().getSender() instanceof Player spiller)) {
            plugin.meldinger().send(ctx.getSource().getSender(), "kommando.kun-spillere");
            return 0;
        }
        PlayerCosmeticProfile profil = plugin.profiler().hent(spiller.getUniqueId());
        boolean ny = !profil.skjulAndre();
        profil.settSkjulAndre(ny);
        plugin.profiler().lagre(spiller.getUniqueId());
        plugin.meldinger().send(spiller, ny ? "kommando.skjul-paa" : "kommando.skjul-av");
        return 1;
    }

    private static int reload(BlokkCosmeticsPlugin plugin,
                              CommandContext<CommandSourceStack> ctx) {
        CommandSender avsender = ctx.getSource().getSender();
        if (plugin.lastPaaNytt()) {
            plugin.meldinger().send(avsender, "kommando.reload-ok",
                    Messages.plassholder("antall",
                            String.valueOf(plugin.register().stoerrelse())));
            return 1;
        }
        plugin.meldinger().send(avsender, "kommando.reload-feil");
        return 0;
    }

    private static int sett(BlokkCosmeticsPlugin plugin,
                            CommandContext<CommandSourceStack> ctx)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {

        Player maal = foerste(ctx);
        String id = StringArgumentType.getString(ctx, "id");
        CosmeticEffect effekt = plugin.register().finn(id).orElse(null);
        if (effekt == null) {
            plugin.meldinger().send(ctx.getSource().getSender(), "kommando.ukjent-kosmetikk",
                    Messages.plassholder("id", id));
            return 0;
        }

        // Ingen omgåelse av opplåsningen: revalideringen ville uansett strippet
        // valget av igjen innen fem sekunder, så en bypass her hjelper ingen.
        if (!plugin.opplaasing().harLaastOpp(maal, effekt)) {
            plugin.meldinger().send(ctx.getSource().getSender(), "kommando.maal-mangler-tilgang",
                    Messages.plassholder("spiller", maal.getName()),
                    Messages.plassholder("kosmetikk", effekt.visningsnavn()));
            return 0;
        }

        plugin.profiler().hent(maal.getUniqueId()).velg(effekt.type(), effekt.id());
        plugin.profiler().lagre(maal.getUniqueId());
        plugin.meldinger().send(ctx.getSource().getSender(), "kommando.satt",
                Messages.plassholder("spiller", maal.getName()),
                Messages.plassholder("kosmetikk", effekt.visningsnavn()));
        return 1;
    }

    private static int toem(BlokkCosmeticsPlugin plugin,
                            CommandContext<CommandSourceStack> ctx)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {

        Player maal = foerste(ctx);
        PlayerCosmeticProfile profil = plugin.profiler().hent(maal.getUniqueId());
        for (CosmeticType type : CosmeticType.values()) {
            profil.fjern(type);
        }
        plugin.profiler().lagre(maal.getUniqueId());
        plugin.meldinger().send(ctx.getSource().getSender(), "kommando.toemt",
                Messages.plassholder("spiller", maal.getName()));
        return 1;
    }

    private static Player foerste(CommandContext<CommandSourceStack> ctx)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        return ctx.getArgument("spiller", PlayerSelectorArgumentResolver.class)
                .resolve(ctx.getSource())
                .getFirst();
    }
}

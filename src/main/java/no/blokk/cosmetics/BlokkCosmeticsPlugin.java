package no.blokk.cosmetics;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import no.blokk.cosmetics.api.CosmeticEffect;
import no.blokk.cosmetics.combat.CooldownTracker;
import no.blokk.cosmetics.command.CosmeticsCommand;
import no.blokk.cosmetics.config.CosmeticLoader;
import no.blokk.cosmetics.config.EffectDefinition;
import no.blokk.cosmetics.config.Messages;
import no.blokk.cosmetics.config.PluginConfig;
import no.blokk.cosmetics.effect.CosmeticRegistry;
import no.blokk.cosmetics.effect.EffectFactory;
import no.blokk.cosmetics.gui.CategoryMenu;
import no.blokk.cosmetics.gui.GuiListener;
import no.blokk.cosmetics.gui.MainMenu;
import no.blokk.cosmetics.listener.CombatListener;
import no.blokk.cosmetics.listener.ConnectionListener;
import no.blokk.cosmetics.listener.DeathListener;
import no.blokk.cosmetics.player.KatalogRydder;
import no.blokk.cosmetics.player.ProfileManager;
import no.blokk.cosmetics.player.UnlockService;
import no.blokk.cosmetics.render.AmbientTask;
import no.blokk.cosmetics.render.ParticleBudget;
import no.blokk.cosmetics.render.VanishService;
import no.blokk.cosmetics.render.ViewerResolver;
import no.blokk.cosmetics.storage.Storage;
import no.blokk.cosmetics.storage.StorageFactory;
import org.bukkit.Bukkit;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;

public final class BlokkCosmeticsPlugin extends JavaPlugin {

    private Storage lagring;
    private ProfileManager profiler;
    private VanishService vanish;

    // Bygges på nytt ved reload.
    private PluginConfig config;
    private Messages meldinger;
    private CosmeticRegistry register;
    private UnlockService opplaasing;
    private MainMenu hovedmeny;
    private AmbientTask ambientTask;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        saveResource("cosmetics.yml", false);

        try {
            lagring = StorageFactory.opprett(getConfig().getConfigurationSection("storage"),
                    getDataFolder());
            lagring.initialiser();
        } catch (Exception e) {
            // Uten lagring ville hvert valg gått tapt ved relog. Bedre å si fra.
            getLogger().log(Level.SEVERE, "Kunne ikke koble til databasen. Deaktiverer.", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        profiler = new ProfileManager(lagring, getLogger(), this::asynkront, this::paaHovedtraad,
                uuid -> Bukkit.getPlayer(uuid) != null);
        vanish = new VanishService(getLogger());

        if (!byggInnmat()) {
            getLogger().severe("Kunne ikke laste kosmetikk. Deaktiverer.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        CosmeticsCommand.registrer(this);

        // Spillere som allerede er inne ved en /reload av serveren.
        for (var spiller : Bukkit.getOnlinePlayers()) {
            profiler.lastInn(spiller.getUniqueId());
        }

        getLogger().info("BlokkCosmetics aktivert med " + register.stoerrelse() + " kosmetikker.");
    }

    @Override
    public void onDisable() {
        rivInnmat();
        if (profiler != null) {
            // Synkront: scheduleren er allerede stengt, så asynkrone jobber
            // ville aldri kjørt.
            profiler.lagreAlleSynkront();
        }
        if (lagring != null) {
            lagring.close();
        }
        getLogger().info("BlokkCosmetics deaktivert.");
    }

    /**
     * Bygger config, katalog, lyttere og task på nytt.
     *
     * <p>Vi bytter ikke ut felter i levende objekter, men kaster hele innmaten
     * og setter den opp igjen. Det sparer oss for en muterbar delt kontekst som
     * ellers ville sneket seg inn i hver eneste konstruktør.
     */
    public boolean lastPaaNytt() {
        rivInnmat();
        reloadConfig();
        return byggInnmat();
    }

    /**
     * Fanger alt som kan gå galt under oppbyggingen. Uten dette kunne en
     * exception midt i {@code lastPaaNytt} etterlate pluginen aktivert uten
     * lyttere og uten render-task, med bare et rått stakksport gjennom
     * Brigadier som forklaring.
     */
    private boolean byggInnmat() {
        try {
            return byggInnmatEllerKast();
        } catch (Exception e) {
            getLogger().log(Level.SEVERE, "BlokkCosmetics kunne ikke bygges opp. "
                    + "Ingen lyttere og ingen render-task kjører: pluginen viser ingen "
                    + "kosmetikk og lagrer ingen nye valg før en /kosmetikk reload "
                    + "lykkes eller serveren startes på nytt.", e);
            return false;
        }
    }

    private boolean byggInnmatEllerKast() {
        config = PluginConfig.fra(getConfig());
        meldinger = Messages.last(this);

        File katalogfil = new File(getDataFolder(), "cosmetics.yml");
        YamlConfiguration katalog = new YamlConfiguration();
        boolean katalogPaalitelig = true;
        try {
            katalog.load(katalogfil);
        } catch (IOException | InvalidConfigurationException e) {
            // Hele fila er ubrukelig. Registeret blir tomt, men ingen valg ryddes:
            // et tomt register er ikke det samme som at kosmetikken er borte.
            getLogger().log(Level.WARNING, "cosmetics.yml kunne ikke leses. "
                    + "Ingen kosmetikk lastes, og ingen spillervalg røres.", e);
            katalogPaalitelig = false;
        }

        CosmeticLoader.Resultat lastet = CosmeticLoader.last(katalog);

        for (String feil : lastet.feil()) {
            getLogger().warning("cosmetics.yml: " + feil);
            katalogPaalitelig = false;
        }

        List<CosmeticEffect> effekter = new ArrayList<>();
        for (EffectDefinition d : lastet.definisjoner()) {
            try {
                effekter.add(EffectFactory.bygg(d));
            } catch (IllegalArgumentException e) {
                // Én dårlig oppføring skal aldri velte de andre 42.
                getLogger().warning("cosmetics.yml: '" + d.id() + "': " + e.getMessage());
                katalogPaalitelig = false;
            }
        }

        register = new CosmeticRegistry(effekter);
        opplaasing = new UnlockService(register);
        opplaasing.registrerPermissions();

        // Kun en katalog uten en eneste feil har lov til å rydde bort spillervalg.
        KatalogRydder rydder =
                new KatalogRydder(register, opplaasing, meldinger, katalogPaalitelig);
        profiler.settRydder(rydder);

        ViewerResolver seere = new ViewerResolver(profiler, vanish);
        ParticleBudget budsjett = new ParticleBudget(
                config.ytelse().maksPunkterPerSekund(), System::currentTimeMillis);
        CooldownTracker combatTag =
                new CooldownTracker(config.combatTagMillis(), System::currentTimeMillis);
        CooldownTracker treffCooldown =
                new CooldownTracker(config.treffCooldownMillis(), System::currentTimeMillis);

        hovedmeny = new MainMenu(meldinger);
        CategoryMenu kategorimeny =
                new CategoryMenu(register, profiler, opplaasing, meldinger);

        var sjef = getServer().getPluginManager();
        sjef.registerEvents(new ConnectionListener(
                profiler, budsjett, combatTag, treffCooldown), this);
        sjef.registerEvents(new CombatListener(config, register, profiler,
                opplaasing, seere, combatTag, treffCooldown), this);
        sjef.registerEvents(new DeathListener(
                config, register, profiler, opplaasing, seere), this);
        sjef.registerEvents(new GuiListener(register, profiler, opplaasing,
                meldinger, hovedmeny, kategorimeny), this);

        ambientTask = new AmbientTask(this, config, register, profiler, rydder,
                seere, budsjett, combatTag, getLogger());
        ambientTask.start();

        return true;
    }

    private void rivInnmat() {
        if (ambientTask != null) {
            ambientTask.stopp();
            ambientTask = null;
        }
        HandlerList.unregisterAll(this);
        if (profiler != null) {
            // Rydderen validerer mot en katalog som nå er på vei ut.
            profiler.settRydder(null);
        }
        if (opplaasing != null) {
            // Uten dette henger permissions for slettede id-er igjen.
            opplaasing.avregistrerPermissions();
            opplaasing = null;
        }
    }

    private void asynkront(Runnable oppgave) {
        Bukkit.getScheduler().runTaskAsynchronously(this, oppgave);
    }

    /**
     * Kjører på hovedtråden. Er vi der allerede — eller er pluginen på vei ned,
     * der scheduleren avviser nye oppgaver — kjøres jobben direkte.
     */
    private void paaHovedtraad(Runnable oppgave) {
        if (Bukkit.isPrimaryThread() || !isEnabled()) {
            oppgave.run();
            return;
        }
        Bukkit.getScheduler().runTask(this, oppgave);
    }

    public CosmeticRegistry register() {
        return register;
    }

    public UnlockService opplaasing() {
        return opplaasing;
    }

    public ProfileManager profiler() {
        return profiler;
    }

    public Messages meldinger() {
        return meldinger;
    }

    public MainMenu hovedmeny() {
        return hovedmeny;
    }
}

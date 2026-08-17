package no.blokk.cosmetics.api;

import java.util.List;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * Alt en effekt trenger for å tegne seg selv.
 *
 * @param origo       der effekten tegnes
 * @param yaw         kildens retning i grader; kun FOTSPOR bruker den
 * @param seere       ferdig filtrert og kappet liste
 * @param tick        global tick, driver mønsterets fase
 * @param intensitet  1.0 normalt, lavere under combat
 * @param maksPunkter hardt tak fra budsjettet
 */
public record EffectContext(
        Location origo,
        float yaw,
        List<Player> seere,
        long tick,
        double intensitet,
        int maksPunkter) {
}

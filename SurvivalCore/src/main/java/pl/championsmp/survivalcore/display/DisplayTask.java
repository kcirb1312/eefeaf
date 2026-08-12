package pl.championsmp.survivalcore.display;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.ScoreboardManager;
import pl.championsmp.survivalcore.SurvivalCore;
import pl.championsmp.survivalcore.pvp.PvPDivision;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class DisplayTask extends BukkitRunnable {

    private static final String OBJECTIVE_NAME =
            "champion_sb";

    private final SurvivalCore plugin;

    private final Map<UUID, Set<String>> previousLines =
            new HashMap<>();

    public DisplayTask(
            SurvivalCore plugin
    ) {
        this.plugin = plugin;
    }

    @Override
    public void run() {

        for (Player player : Bukkit.getOnlinePlayers()) {

            UUID uuid =
                    player.getUniqueId();

            if (!plugin.getAuthManager()
                    .isLoggedIn(uuid)) {

                clearSidebar(player);
                continue;
            }

            updateSidebar(player);
        }
    }

    private void updateSidebar(
            Player player
    ) {

        ScoreboardManager manager =
                Bukkit.getScoreboardManager();

        if (manager == null) {
            return;
        }

        Scoreboard board =
                player.getScoreboard();

        Objective objective =
                board.getObjective(
                        OBJECTIVE_NAME
                );

        if (objective == null) {

            objective =
                    board.registerNewObjective(
                            OBJECTIVE_NAME,
                            Criteria.DUMMY,
                            ChatColor.DARK_RED
                                    + ChatColor.BOLD.toString()
                                    + "CHAMPION"
                                    + ChatColor.WHITE
                                    + ChatColor.BOLD
                                    + "SMP.PL"
                    );

            objective.setDisplaySlot(
                    DisplaySlot.SIDEBAR
            );
        }

        UUID uuid =
                player.getUniqueId();

        Set<String> oldLines =
                previousLines.getOrDefault(
                        uuid,
                        new HashSet<>()
                );

        for (String oldLine : oldLines) {
            board.resetScores(oldLine);
        }

        Set<String> newLines =
                new HashSet<>();

        String rank =
                plugin.getPlayerManager()
                        .getRank(uuid);

        double balance =
                plugin.getPlayerManager()
                        .getBalance(uuid);

        PvPDivision division =
                plugin.getPvPListener()
                        .getDivision(uuid);

        if (division == null) {
            division =
                    PvPDivision.NORMAL;
        }

        int pvpPoints =
                plugin.getPvPListener()
                        .getPoints(uuid);

        int score = 10;

        score = setLine(
                objective,
                newLines,
                ChatColor.DARK_RED
                        + "» "
                        + ChatColor.GRAY
                        + "Ranga: "
                        + ChatColor.RED
                        + rank,
                score
        );

        score = setLine(
                objective,
                newLines,
                ChatColor.DARK_RED
                        + "» "
                        + ChatColor.GRAY
                        + "Portfel: "
                        + ChatColor.GREEN
                        + String.format(
                        Locale.US,
                        "%.2f$",
                        balance
                ),
                score
        );

        /*
         * Każda linia scoreboardu musi być unikalna.
         * Dlatego separatory mają różne kody formatowania.
         */
        score = setLine(
                objective,
                newLines,
                ChatColor.DARK_GRAY
                        + "----------------"
                        + ChatColor.RESET,
                score
        );

        score = setLine(
                objective,
                newLines,
                ChatColor.DARK_RED
                        + ChatColor.BOLD.toString()
                        + " STATYSTYKI PVP",
                score
        );

        score = setLine(
                objective,
                newLines,
                ChatColor.GRAY
                        + " • Punkty: "
                        + ChatColor.LIGHT_PURPLE
                        + pvpPoints,
                score
        );

        score = setLine(
                objective,
                newLines,
                ChatColor.GRAY
                        + " • Dywizja: "
                        + division.getDisplayName(),
                score
        );

        score = setLine(
                objective,
                newLines,
                ChatColor.DARK_GRAY
                        + "----------------"
                        + ChatColor.GRAY,
                score
        );

        score = setLine(
                objective,
                newLines,
                ChatColor.GRAY
                        + " Tryb: "
                        + ChatColor.RED
                        + "SURVIVAL",
                score
        );

        previousLines.put(
                uuid,
                newLines
        );

        player.setScoreboard(board);
    }

    private int setLine(
            Objective objective,
            Set<String> lines,
            String text,
            int score
    ) {

        objective
                .getScore(text)
                .setScore(score);

        lines.add(text);

        return score - 1;
    }

    private void clearSidebar(
            Player player
    ) {

        UUID uuid =
                player.getUniqueId();

        Scoreboard board =
                player.getScoreboard();

        Set<String> lines =
                previousLines.remove(uuid);

        if (lines != null) {

            for (String line : lines) {
                board.resetScores(line);
            }
        }

        Objective objective =
                board.getObjective(
                        OBJECTIVE_NAME
                );

        if (objective != null) {
            objective.unregister();
        }
    }
}
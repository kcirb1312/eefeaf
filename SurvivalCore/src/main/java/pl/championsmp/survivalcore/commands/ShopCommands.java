package pl.championsmp.survivalcore.commands;

import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import pl.championsmp.survivalcore.SurvivalCore;
import pl.championsmp.survivalcore.database.ItemSerializer;
import pl.championsmp.survivalcore.gui.market.MarketCategory;
import pl.championsmp.survivalcore.gui.market.MarketGUIManager;

import java.util.HashMap;

public class ShopCommands implements CommandExecutor {

    private final SurvivalCore plugin;

    public ShopCommands(SurvivalCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(
            @NotNull CommandSender sender,
            @NotNull Command command,
            @NotNull String label,
            @NotNull String[] args
    ) {

        if (!(sender instanceof Player player)) {

            sender.sendMessage(
                    ChatColor.RED
                            + "Ta komenda jest dostępna tylko dla graczy!"
            );

            return true;
        }

        String cmd =
                command.getName()
                        .toLowerCase();

        if (cmd.equals("sklep")
                || cmd.equals("rynek")) {

            MarketGUIManager.openMainMenu(player);

            return true;
        }

        if (cmd.equals("wystaw")) {

            handleSellCommand(
                    player,
                    args
            );

            return true;
        }

        return false;
    }

    private void handleSellCommand(
            Player player,
            String[] args
    ) {

        if (args.length < 1) {

            player.sendMessage(
                    ChatColor.RED
                            + "Poprawne użycie: /wystaw <cena>"
            );

            return;
        }

        double price;

        try {

            price =
                    Double.parseDouble(
                            args[0]
                    );

        } catch (NumberFormatException e) {

            player.sendMessage(
                    ChatColor.RED
                            + "Podana cena nie jest prawidłową liczbą!"
            );

            return;
        }

        if (!Double.isFinite(price)
                || price <= 0) {

            player.sendMessage(
                    ChatColor.RED
                            + "Cena musi być większa od zera!"
            );

            return;
        }

        ItemStack itemInHand =
                player.getInventory()
                        .getItemInMainHand();

        if (itemInHand == null
                || itemInHand.getType().isAir()) {

            player.sendMessage(
                    ChatColor.RED
                            + "Musisz trzymać przedmiot "
                            + "w ręce, aby go wystawić!"
            );

            return;
        }

        /*
         * Tworzymy niezależną kopię przedmiotu.
         *
         * Dzięki temu operacja asynchroniczna nie korzysta
         * bezpośrednio z ItemStacka znajdującego się
         * w inventory gracza.
         */
        ItemStack itemToSell =
                itemInHand.clone();

        String category =
                detectCategory(
                        itemToSell
                );

        /*
         * Oferta jest ważna 48 godzin.
         */
        long expireTime =
                System.currentTimeMillis()
                        + (48L * 60L * 60L * 1000L);

        /*
         * Rezerwujemy przedmiot natychmiast.
         *
         * Jeżeli zapis SQLite się nie powiedzie,
         * przedmiot zostanie zwrócony.
         */
        player.getInventory()
                .setItemInMainHand(
                        new ItemStack(
                                Material.AIR
                        )
                );

        player.updateInventory();

        player.sendMessage(
                ChatColor.YELLOW
                        + "Zapisywanie oferty na rynku..."
        );

        plugin.getDatabaseManager()
                .convertAndSaveMarketItemAsync(
                        player.getName(),
                        itemToSell,
                        price,
                        expireTime,
                        category
                )
                .whenComplete(
                        (success, throwable) -> {

                            plugin.getServer()
                                    .getScheduler()
                                    .runTask(
                                            plugin,
                                            () -> {

                                                /*
                                                 * Operacja zakończyła się
                                                 * wyjątkiem.
                                                 */
                                                if (throwable != null) {

                                                    plugin.getLogger()
                                                            .severe(
                                                                    "[Market] "
                                                                            + "Błąd podczas "
                                                                            + "zapisu oferty "
                                                                            + "gracza "
                                                                            + player.getName()
                                                            );

                                                    throwable.printStackTrace();

                                                    restoreItem(
                                                            player,
                                                            itemToSell
                                                    );

                                                    return;
                                                }

                                                /*
                                                 * SQLite potwierdziło zapis.
                                                 */
                                                if (Boolean.TRUE.equals(
                                                        success
                                                )) {

                                                    player.sendMessage(
                                                            ChatColor.DARK_RED
                                                                    + "ChampionSMP.pl "
                                                                    + ChatColor.DARK_GRAY
                                                                    + "» "
                                                                    + ChatColor.GREEN
                                                                    + "Pomyślnie wystawiono "
                                                                    + "przedmiot na rynek za cenę: "
                                                                    + ChatColor.YELLOW
                                                                    + String.format(
                                                                    java.util.Locale.US,
                                                                    "%.2f",
                                                                    price
                                                            )
                                                                    + "$"
                                                    );

                                                    return;
                                                }

                                                /*
                                                 * SQLite zwróciło false.
                                                 *
                                                 * Oferta nie została zapisana,
                                                 * więc item musi wrócić.
                                                 */
                                                restoreItem(
                                                        player,
                                                        itemToSell
                                                );
                                            }
                                    );
                        }
                );
    }

    /**
     * Przywraca przedmiot graczowi.
     *
     * Jeżeli gracz jest online:
     * - próbujemy dodać item do inventory,
     * - jeżeli inventory jest pełne, wyrzucamy leftovers obok gracza.
     *
     * Jeżeli gracz jest offline:
     * - zapisujemy item do systemu recovery.
     *
     * Trwały system recovery zostanie podłączony
     * w SQLiteManager.java.
     */
    private void restoreItem(
            Player player,
            ItemStack item
    ) {

        if (item == null
                || item.getType().isAir()) {

            return;
        }

        if (!player.isOnline()) {

            saveRecoveryItem(
                    player.getName(),
                    item
            );

            return;
        }

        HashMap<Integer, ItemStack> leftovers =
                player.getInventory()
                        .addItem(
                                item.clone()
                        );

        for (ItemStack leftover :
                leftovers.values()) {

            if (leftover == null
                    || leftover.getType().isAir()) {

                continue;
            }

            player.getWorld()
                    .dropItemNaturally(
                            player.getLocation(),
                            leftover
                    );
        }

        player.updateInventory();

        player.sendMessage(
                ChatColor.RED
                        + "Nie udało się wystawić "
                        + "przedmiotu na rynek."
        );

        player.sendMessage(
                ChatColor.YELLOW
                        + "Przedmiot został zwrócony."
        );

        if (!leftovers.isEmpty()) {

            player.sendMessage(
                    ChatColor.YELLOW
                            + "Ekwipunek był pełny. "
                            + "Część przedmiotu została "
                            + "wyrzucona obok Ciebie."
            );
        }
    }

    /**
     * Przygotowuje item do systemu recovery.
     *
     * Na tym etapie metoda pozostaje kompatybilna
     * z obecnym SQLiteManager.
     *
     * W kolejnym kroku podłączymy tutaj trwałą tabelę
     * pending_items oraz automatyczne odzyskiwanie
     * po wejściu gracza na serwer.
     */
    private void saveRecoveryItem(
            String playerName,
            ItemStack item
    ) {

        try {

            String serialized =
                    ItemSerializer.serialize(
                            item
                    );

            plugin.getLogger()
                    .warning(
                            "[Market] "
                                    + "Przygotowano recovery item "
                                    + "dla gracza "
                                    + playerName
                                    + ". "
                                    + "Serialized length="
                                    + serialized.length()
                    );

            plugin.getLogger()
                    .warning(
                            "[Market] "
                                    + "Trwały system recovery "
                                    + "zostanie zapisany w SQLite."
                    );

        } catch (Exception e) {

            plugin.getLogger()
                    .severe(
                            "[Market] "
                                    + "KRYTYCZNY BŁĄD: nie udało się "
                                    + "zserializować itemu recovery "
                                    + "dla gracza "
                                    + playerName
                    );

            e.printStackTrace();
        }
    }

    /**
     * Automatyczne przypisywanie kategorii rynku.
     */
    private String detectCategory(
            ItemStack item
    ) {

        Material material =
                item.getType();

        String typeName =
                material.name();

        /*
         * Broń oraz uzbrojenie.
         */
        if (typeName.contains("SWORD")
                || typeName.contains("BOW")
                || typeName.contains("CROSSBOW")
                || typeName.contains("TRIDENT")
                || typeName.contains("HELMET")
                || typeName.contains("CHESTPLATE")
                || typeName.contains("LEGGINGS")
                || typeName.contains("BOOTS")
                || typeName.contains("SHIELD")) {

            return MarketCategory.WEAPONS.name();
        }

        /*
         * Narzędzia.
         */
        if (typeName.contains("PICKAXE")
                || typeName.contains("AXE")
                || typeName.contains("SHOVEL")
                || typeName.contains("HOE")
                || typeName.contains("SHEARS")
                || typeName.contains("FISHING_ROD")
                || typeName.contains("FLINT_AND_STEEL")) {

            return MarketCategory.TOOLS.name();
        }

        /*
         * Wszystko pozostałe.
         */
        return MarketCategory.SPECIAL.name();
    }
}
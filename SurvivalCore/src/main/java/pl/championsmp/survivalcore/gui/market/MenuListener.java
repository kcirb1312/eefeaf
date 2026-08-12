package pl.championsmp.survivalcore.gui.market;

import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;
import pl.championsmp.survivalcore.SurvivalCore;
import pl.championsmp.survivalcore.database.SQLiteManager;

import java.util.Comparator;
import java.util.Locale;

public class MenuListener implements Listener {

    private static final int ITEMS_PER_PAGE = 45;

    private final SurvivalCore plugin;

    public MenuListener(
            SurvivalCore plugin
    ) {
        this.plugin = plugin;
    }

    @EventHandler(
            priority = EventPriority.HIGHEST
    )
    public void onMarketClick(
            InventoryClickEvent event
    ) {

        String title =
                event.getView().getTitle();

        if (!title.startsWith(
                MarketGUIManager.TITLE_PREFIX
        )) {
            return;
        }

        event.setCancelled(true);

        if (!(event.getWhoClicked()
                instanceof Player player)) {
            return;
        }

        int rawSlot =
                event.getRawSlot();

        if (rawSlot < 0
                || rawSlot >= event.getView()
                .getTopInventory()
                .getSize()) {
            return;
        }

        if (event.getCurrentItem() == null
                || event.getCurrentItem()
                .getType()
                .isAir()) {
            return;
        }

        int page =
                getCurrentPage(title);

        int totalPages =
                getTotalPages(title);

        MenuFilter currentFilter =
                getCurrentFilter(
                        title
                );

        String currentSearch =
                getCurrentSearch(
                        title
                );

        switch (rawSlot) {

            case 45 -> {

                if (page > 1) {

                    refresh(
                            player,
                            page - 1,
                            currentFilter,
                            currentSearch
                    );
                }
            }

            case 46 -> {

                cycleFilter(
                        player,
                        page,
                        currentFilter,
                        currentSearch
                );
            }

            case 47 -> {

                player.closeInventory();

                player.sendMessage(
                        ChatColor.AQUA
                                + "════════════════════════════"
                );

                player.sendMessage(
                        ChatColor.YELLOW
                                + "WYSZUKIWANIE RYNKU"
                );

                player.sendMessage(
                        ChatColor.GRAY
                                + "Wyszukiwanie tekstowe "
                                + "jest dostępne przez:"
                );

                player.sendMessage(
                        ChatColor.YELLOW
                                + "/rynek <fraza>"
                );

                player.sendMessage(
                        ChatColor.GRAY
                                + "Przykład: "
                                + ChatColor.WHITE
                                + "/rynek diamond"
                );

                player.sendMessage(
                        ChatColor.AQUA
                                + "════════════════════════════"
                );
            }

            case 48 -> {

                refresh(
                        player,
                        1,
                        MenuFilter.TOOLS,
                        currentSearch
                );
            }

            case 49 -> {

                player.closeInventory();
            }

            case 50 -> {

                player.closeInventory();

                player.sendMessage(
                        ChatColor.GOLD
                                + "Twoje oferty"
                );

                player.sendMessage(
                        ChatColor.GRAY
                                + "System zarządzania własnymi "
                                + "ofertami zostanie podpięty "
                                + "do kolejnego modułu."
                );
            }

            case 51 -> {

                refresh(
                        player,
                        1,
                        MenuFilter.SPECIAL,
                        currentSearch
                );
            }

            case 53 -> {

                if (page < totalPages) {

                    refresh(
                            player,
                            page + 1,
                            currentFilter,
                            currentSearch
                    );

                } else {

                    player.sendMessage(
                            ChatColor.RED
                                    + "Brak kolejnych stron."
                    );
                }
            }

            default -> {

                if (rawSlot >= 0
                        && rawSlot < ITEMS_PER_PAGE) {

                    handlePurchase(
                            player,
                            page,
                            rawSlot,
                            currentFilter,
                            currentSearch
                    );
                }
            }
        }
    }

    @EventHandler(
            priority = EventPriority.HIGHEST
    )
    public void onMarketDrag(
            InventoryDragEvent event
    ) {

        String title =
                event.getView().getTitle();

        if (title.startsWith(
                MarketGUIManager.TITLE_PREFIX
        )) {

            event.setCancelled(true);
        }
    }

    private void handlePurchase(
            Player player,
            int page,
            int slot,
            MenuFilter filter,
            String search
    ) {

        if (!player.isOnline()) {
            return;
        }

        player.sendMessage(
                ChatColor.YELLOW
                        + "Sprawdzam ofertę..."
        );

        plugin.getDatabaseManager()
                .getActiveMarketItemsAsync(
                        activeOffers -> {

                            if (!player.isOnline()) {
                                return;
                            }

                            filterAndSort(
                                    activeOffers,
                                    filter,
                                    search
                            );

                            int index =
                                    (page - 1)
                                            * ITEMS_PER_PAGE
                                            + slot;

                            if (index < 0
                                    || index >= activeOffers.size()) {

                                sendSync(
                                        player,
                                        ChatColor.RED
                                                + "Ta oferta nie jest "
                                                + "już dostępna."
                                );

                                refresh(
                                        player,
                                        page,
                                        filter,
                                        search
                                );

                                return;
                            }

                            MarketItem marketItem =
                                    activeOffers.get(index);

                            plugin.getDatabaseManager()
                                    .purchaseMarketItemAsync(
                                            player.getName(),
                                            marketItem.getId()
                                    )
                                    .thenAccept(
                                            result ->
                                                    plugin.getServer()
                                                            .getScheduler()
                                                            .runTask(
                                                                    plugin,
                                                                    () ->
                                                                            handlePurchaseResult(
                                                                                    player,
                                                                                    result,
                                                                                    page,
                                                                                    filter,
                                                                                    search
                                                                            )
                                                            )
                                    );
                        }
                );
    }

    private void filterAndSort(
            java.util.List<MarketItem> items,
            MenuFilter filter,
            String search
    ) {

        if (items == null) {
            return;
        }

        String normalizedSearch =
                search == null
                        ? ""
                        : search.trim()
                        .toLowerCase(Locale.ROOT);

        items.removeIf(
                item -> {

                    if (item == null
                            || item.getItemStack() == null
                            || item.getItemStack()
                            .getType()
                            .isAir()) {

                        return true;
                    }

                    if (item.isExpired()) {
                        return true;
                    }

                    if (!normalizedSearch.isEmpty()) {

                        String materialName =
                                item.getItemStack()
                                        .getType()
                                        .name()
                                        .toLowerCase(
                                                Locale.ROOT
                                        );

                        String displayName =
                                "";

                        if (item.getItemStack()
                                .hasItemMeta()
                                && item.getItemStack()
                                .getItemMeta() != null
                                && item.getItemStack()
                                .getItemMeta()
                                .hasDisplayName()) {

                            displayName =
                                    ChatColor.stripColor(
                                            item.getItemStack()
                                                    .getItemMeta()
                                                    .getDisplayName()
                                    ).toLowerCase(
                                            Locale.ROOT
                                    );
                        }

                        if (!materialName.contains(
                                normalizedSearch
                        )
                                && !displayName.contains(
                                normalizedSearch
                        )) {

                            return true;
                        }
                    }

                    return !matchesFilter(
                            item,
                            filter
                    );
                }
        );

        sortItems(
                items,
                filter
        );
    }

    private boolean matchesFilter(
            MarketItem item,
            MenuFilter filter
    ) {

        if (filter == null
                || filter == MenuFilter.NONE) {

            return true;
        }

        if (filter == MenuFilter.SPECIAL) {

            return item.getCategory()
                    == MarketCategory.SPECIAL;
        }

        if (filter == MenuFilter.TOOLS) {

            ItemStack itemStack =
                    item.getItemStack();

            String name =
                    itemStack.getType()
                            .name()
                            .toUpperCase(
                                    Locale.ROOT
                            );

            return isTool(
                    name
            );
        }

        return true;
    }

    private boolean isTool(
            String name
    ) {

        return name.contains("PICKAXE")
                || name.contains("AXE")
                || name.contains("SHOVEL")
                || name.contains("HOE")
                || name.contains("SWORD")
                || name.contains("BOW")
                || name.contains("CROSSBOW")
                || name.contains("TRIDENT")
                || name.contains("SHEARS")
                || name.contains("FISHING_ROD")
                || name.contains("FLINT_AND_STEEL")
                || name.contains("SHIELD")
                || name.contains("HELMET")
                || name.contains("CHESTPLATE")
                || name.contains("LEGGINGS")
                || name.contains("BOOTS");
    }

    private void sortItems(
            java.util.List<MarketItem> items,
            MenuFilter filter
    ) {

        if (filter == null
                || filter == MenuFilter.NONE) {

            items.sort(
                    Comparator.comparingInt(
                            MarketItem::getId
                    ).reversed()
            );

            return;
        }

        if (filter == MenuFilter.PRICE_LOWEST
                || filter == MenuFilter.LOWEST_PRICE) {

            items.sort(
                    Comparator.comparingDouble(
                            MarketItem::getPrice
                    ).thenComparing(
                            Comparator.comparingInt(
                                    MarketItem::getId
                            ).reversed()
                    )
            );

            return;
        }

        if (filter == MenuFilter.PRICE_HIGHEST
                || filter == MenuFilter.HIGHEST_PRICE) {

            items.sort(
                    Comparator.comparingDouble(
                                    MarketItem::getPrice
                            )
                            .reversed()
                            .thenComparing(
                                    Comparator.comparingInt(
                                            MarketItem::getId
                                    ).reversed()
                            )
            );

            return;
        }

        if (filter == MenuFilter.DATE_OLDEST
                || filter == MenuFilter.OLDEST) {

            items.sort(
                    Comparator.comparingInt(
                            MarketItem::getId
                    )
            );

            return;
        }

        items.sort(
                Comparator.comparingInt(
                        MarketItem::getId
                ).reversed()
        );
    }

    private void handlePurchaseResult(
            Player player,
            SQLiteManager.PurchaseResult result,
            int page,
            MenuFilter filter,
            String search
    ) {

        if (!player.isOnline()) {
            return;
        }

        if (!result.success()) {

            player.sendMessage(
                    ChatColor.RED
                            + "✖ "
                            + result.message()
            );

            refresh(
                    player,
                    page,
                    filter,
                    search
            );

            return;
        }

        MarketItem purchased =
                result.item();

        if (purchased == null
                || purchased.getItemStack() == null) {

            player.sendMessage(
                    ChatColor.RED
                            + "Zakup został wykonany, "
                            + "ale przedmiot jest nieprawidłowy."
            );

            return;
        }

        ItemStack item =
                purchased.getItemStack()
                        .clone();

        java.util.HashMap<Integer, ItemStack>
                leftovers =
                player.getInventory()
                        .addItem(item);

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

        if (!leftovers.isEmpty()) {

            player.sendMessage(
                    ChatColor.YELLOW
                            + "⚠ Ekwipunek był pełny. "
                            + "Reszta została wyrzucona obok Ciebie."
            );
        }

        player.sendMessage(
                ChatColor.GREEN
                        + "✔ Zakupiono "
                        + ChatColor.YELLOW
                        + getItemName(item)
                        + ChatColor.GREEN
                        + " za "
                        + ChatColor.GOLD
                        + String.format(
                        Locale.US,
                        "%.2f",
                        result.price()
                )
                        + "$."
        );

        refresh(
                player,
                page,
                filter,
                search
        );
    }

    private void cycleFilter(
            Player player,
            int page,
            MenuFilter currentFilter,
            String search
    ) {

        MenuFilter next =
                currentFilter.next();

        refresh(
                player,
                page,
                next,
                search
        );
    }

    private void refresh(
            Player player,
            int page,
            MenuFilter filter,
            String search
    ) {

        if (!player.isOnline()) {
            return;
        }

        plugin.getMarketGUIManager()
                .openMarketMenu(
                        player,
                        Math.max(
                                1,
                                page
                        ),
                        filter,
                        search
                );
    }

    private int getCurrentPage(
            String title
    ) {

        try {

            int marker =
                    title.indexOf("Strona ");

            if (marker < 0) {
                return 1;
            }

            int start =
                    marker + "Strona ".length();

            int end =
                    title.indexOf(
                            "/",
                            start
                    );

            if (end < 0) {
                return 1;
            }

            return Math.max(
                    1,
                    Integer.parseInt(
                            title.substring(
                                    start,
                                    end
                            ).trim()
                    )
            );

        } catch (Exception ignored) {

            return 1;
        }
    }

    private int getTotalPages(
            String title
    ) {

        try {

            int marker =
                    title.indexOf("Strona ");

            if (marker < 0) {
                return 1;
            }

            int slash =
                    title.indexOf(
                            "/",
                            marker
                    );

            if (slash < 0) {
                return 1;
            }

            int end =
                    title.indexOf(
                            " ",
                            slash
                    );

            String total;

            if (end < 0) {

                total =
                        title.substring(
                                slash + 1
                        );

            } else {

                total =
                        title.substring(
                                slash + 1,
                                end
                        );
            }

            return Math.max(
                    1,
                    Integer.parseInt(
                            total.trim()
                    )
            );

        } catch (Exception ignored) {

            return 1;
        }
    }

    private MenuFilter getCurrentFilter(
            String title
    ) {

        /*
         * Filtr nie jest obecnie zapisywany
         * bezpośrednio w tytule GUI.
         *
         * Domyślnie przyjmujemy NONE.
         *
         * Kolejne odświeżenia filtrów są przekazywane
         * bezpośrednio przez refresh().
         */
        return MenuFilter.NONE;
    }

    private String getCurrentSearch(
            String title
    ) {

        /*
         * Wyszukiwanie zostanie w pełni podpięte
         * po poprawieniu /rynek <fraza> w ShopCommands.
         */
        return "";
    }

    private String getItemName(
            ItemStack item
    ) {

        if (item.hasItemMeta()
                && item.getItemMeta() != null
                && item.getItemMeta()
                .hasDisplayName()) {

            return item.getItemMeta()
                    .getDisplayName();
        }

        String name =
                item.getType()
                        .name()
                        .toLowerCase(
                                Locale.ROOT
                        )
                        .replace(
                                '_',
                                ' '
                        );

        if (name.isEmpty()) {
            return "przedmiot";
        }

        return Character.toUpperCase(
                name.charAt(0)
        ) + name.substring(1);
    }

    private void sendSync(
            Player player,
            String message
    ) {

        plugin.getServer()
                .getScheduler()
                .runTask(
                        plugin,
                        () -> {

                            if (player.isOnline()) {
                                player.sendMessage(
                                        message
                                );
                            }
                        }
                );
    }
}
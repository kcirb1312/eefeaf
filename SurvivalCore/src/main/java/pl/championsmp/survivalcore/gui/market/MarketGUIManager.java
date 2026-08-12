package pl.championsmp.survivalcore.gui.market;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import pl.championsmp.survivalcore.SurvivalCore;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class MarketGUIManager {

    public static final int ITEMS_PER_PAGE = 45;

    public static final String TITLE_PREFIX =
            ChatColor.DARK_GRAY + "Rynek";

    private static final DecimalFormat PRICE_FORMAT =
            new DecimalFormat(
                    "0.00",
                    DecimalFormatSymbols.getInstance(Locale.US)
            );

    public static void openMainMenu(Player player) {

        if (player == null || !player.isOnline()) {
            return;
        }

        SurvivalCore plugin =
                SurvivalCore.getInstance();

        if (plugin == null
                || !plugin.isEnabled()
                || plugin.getDatabaseManager() == null) {
            return;
        }

        plugin.getMarketGUIManager()
                .openMarketMenu(
                        player,
                        1,
                        MenuFilter.NONE,
                        ""
                );
    }

    public void openMarketMenu(
            Player player,
            int page,
            MenuFilter filter,
            String searchName
    ) {

        if (player == null || !player.isOnline()) {
            return;
        }

        SurvivalCore plugin =
                SurvivalCore.getInstance();

        if (plugin == null
                || !plugin.isEnabled()
                || plugin.getDatabaseManager() == null) {
            return;
        }

        MenuFilter finalFilter =
                filter == null
                        ? MenuFilter.NONE
                        : filter;

        String finalSearch =
                searchName == null
                        ? ""
                        : searchName.trim();

        plugin.getDatabaseManager()
                .getActiveMarketItemsAsync(
                        activeOffers -> {

                            if (!player.isOnline()) {
                                return;
                            }

                            List<MarketItem> filtered =
                                    filterItems(
                                            activeOffers,
                                            finalFilter,
                                            finalSearch
                                    );

                            sortItems(
                                    filtered,
                                    finalFilter
                            );

                            int totalOffers =
                                    filtered.size();

                            int totalPages =
                                    Math.max(
                                            1,
                                            (int) Math.ceil(
                                                    (double) totalOffers
                                                            / ITEMS_PER_PAGE
                                            )
                                    );

                            int targetPage =
                                    Math.max(
                                            1,
                                            Math.min(
                                                    page,
                                                    totalPages
                                            )
                                    );

                            Inventory inventory =
                                    Bukkit.createInventory(
                                            null,
                                            54,
                                            createTitle(
                                                    targetPage,
                                                    totalPages,
                                                    finalFilter,
                                                    finalSearch
                                            )
                                    );

                            int start =
                                    (targetPage - 1)
                                            * ITEMS_PER_PAGE;

                            int end =
                                    Math.min(
                                            start + ITEMS_PER_PAGE,
                                            totalOffers
                                    );

                            int slot = 0;

                            for (int i = start; i < end; i++) {

                                MarketItem marketItem =
                                        filtered.get(i);

                                inventory.setItem(
                                        slot,
                                        createMarketDisplay(
                                                marketItem
                                        )
                                );

                                slot++;
                            }

                            fillBottomBar(
                                    inventory,
                                    targetPage,
                                    totalPages,
                                    totalOffers,
                                    finalFilter,
                                    finalSearch
                            );

                            player.openInventory(
                                    inventory
                            );
                        }
                );
    }

    private List<MarketItem> filterItems(
            List<MarketItem> source,
            MenuFilter filter,
            String search
    ) {

        List<MarketItem> result =
                new ArrayList<>();

        if (source == null) {
            return result;
        }

        String normalizedSearch =
                search == null
                        ? ""
                        : search.trim()
                        .toLowerCase(Locale.ROOT);

        for (MarketItem item : source) {

            if (item == null) {
                continue;
            }

            ItemStack itemStack =
                    item.getItemStack();

            if (itemStack == null
                    || itemStack.getType().isAir()) {
                continue;
            }

            if (item.isExpired()) {
                continue;
            }

            if (!normalizedSearch.isEmpty()) {

                String materialName =
                        itemStack.getType()
                                .name()
                                .toLowerCase(
                                        Locale.ROOT
                                );

                String displayName = "";

                ItemMeta meta =
                        itemStack.getItemMeta();

                if (meta != null
                        && meta.hasDisplayName()) {

                    String rawName =
                            meta.getDisplayName();

                    if (rawName != null) {

                        displayName =
                                ChatColor.stripColor(
                                        rawName
                                ).toLowerCase(
                                        Locale.ROOT
                                );
                    }
                }

                if (!materialName.contains(
                        normalizedSearch
                )
                        && !displayName.contains(
                        normalizedSearch
                )) {

                    continue;
                }
            }

            if (!matchesFilter(
                    item,
                    filter
            )) {
                continue;
            }

            result.add(item);
        }

        return result;
    }

    private boolean matchesFilter(
            MarketItem item,
            MenuFilter filter
    ) {

        if (filter == null
                || filter == MenuFilter.NONE
                || filter.isPriceSort()
                || filter.isDateSort()) {

            return true;
        }

        ItemStack itemStack =
                item.getItemStack();

        if (itemStack == null
                || itemStack.getType().isAir()) {
            return false;
        }

        Material material =
                itemStack.getType();

        String name =
                material.name()
                        .toUpperCase(
                                Locale.ROOT
                        );

        if (filter == MenuFilter.TOOLS) {

            return isTool(
                    material,
                    name
            );
        }

        if (filter == MenuFilter.SPECIAL) {

            return item.getCategory()
                    == MarketCategory.SPECIAL;
        }

        return true;
    }

    private boolean isTool(
            Material material,
            String name
    ) {

        return name.contains("PICKAXE")
                || name.contains("AXE")
                || name.contains("SHOVEL")
                || name.contains("HOE")
                || name.contains("SHEARS")
                || name.contains("FISHING_ROD")
                || name.contains("FLINT_AND_STEEL");
    }

    private void sortItems(
            List<MarketItem> items,
            MenuFilter filter
    ) {

        if (items == null || items.isEmpty()) {
            return;
        }

        if (filter == null) {
            filter = MenuFilter.NONE;
        }

        switch (filter) {

            case PRICE_LOWEST:

                items.sort(
                        Comparator
                                .comparingDouble(
                                        MarketItem::getPrice
                                )
                                .thenComparing(
                                        MarketItem::getId
                                )
                );

                break;

            case PRICE_HIGHEST:

                items.sort(
                        Comparator
                                .comparingDouble(
                                        MarketItem::getPrice
                                )
                                .reversed()
                                .thenComparing(
                                        MarketItem::getId,
                                        Comparator.reverseOrder()
                                )
                );

                break;

            case DATE_OLDEST:

                items.sort(
                        Comparator.comparingInt(
                                MarketItem::getId
                        )
                );

                break;

            case DATE_NEWEST:
            case NONE:
            case TOOLS:
            case SPECIAL:

                items.sort(
                        Comparator.comparingInt(
                                MarketItem::getId
                        ).reversed()
                );

                break;
        }
    }

    private ItemStack createMarketDisplay(
            MarketItem marketItem
    ) {

        ItemStack original =
                marketItem.getItemStack();

        if (original == null
                || original.getType().isAir()) {

            return new ItemStack(
                    Material.BARRIER
            );
        }

        ItemStack display =
                original.clone();

        ItemMeta meta =
                display.getItemMeta();

        if (meta == null) {
            return display;
        }

        List<String> lore =
                meta.hasLore()
                        && meta.getLore() != null
                        ? new ArrayList<>(
                        meta.getLore()
                )
                        : new ArrayList<>();

        lore.add(
                ChatColor.DARK_GRAY
                        + "────────────────────"
        );

        lore.add(
                ChatColor.GRAY
                        + "Sprzedawca: "
                        + ChatColor.YELLOW
                        + marketItem.getSellerName()
        );

        lore.add(
                ChatColor.GRAY
                        + "Cena: "
                        + ChatColor.GREEN
                        + PRICE_FORMAT.format(
                        marketItem.getPrice()
                )
                        + "$"
        );

        lore.add(
                ChatColor.GRAY
                        + "Wygasa za: "
                        + ChatColor.RED
                        + formatTime(
                        marketItem.getExpireTime()
                )
        );

        lore.add("");

        lore.add(
                ChatColor.YELLOW
                        + "» Kliknij, aby kupić"
        );

        meta.setLore(lore);

        display.setItemMeta(meta);

        return display;
    }

    private void fillBottomBar(
            Inventory inventory,
            int page,
            int totalPages,
            int totalOffers,
            MenuFilter filter,
            String search
    ) {

        ItemStack filler =
                createGuiItem(
                        Material.GRAY_STAINED_GLASS_PANE,
                        " "
                );

        for (int slot = 45; slot < 54; slot++) {

            inventory.setItem(
                    slot,
                    filler
            );
        }

        if (page > 1) {

            inventory.setItem(
                    45,
                    createGuiItem(
                            Material.ARROW,
                            ChatColor.GREEN
                                    + "« Poprzednia strona",
                            ChatColor.GRAY
                                    + "Przejdź do strony "
                                    + (page - 1)
                    )
            );
        }

        inventory.setItem(
                46,
                createGuiItem(
                        Material.HOPPER,
                        ChatColor.AQUA
                                + "Filtr",
                        ChatColor.GRAY
                                + filter.getDisplayName(),
                        "",
                        ChatColor.YELLOW
                                + "» Kliknij, aby zmienić",
                        ChatColor.DARK_GRAY
                                + filter.getDescription()
                )
        );

        inventory.setItem(
                47,
                createGuiItem(
                        Material.COMPASS,
                        ChatColor.AQUA
                                + "🔍 Wyszukiwanie",
                        ChatColor.GRAY
                                + "Aktualnie: "
                                + ChatColor.YELLOW
                                + (
                                search == null
                                        || search.isBlank()
                                        ? "Wszystko"
                                        : search
                        )
                )
        );

        inventory.setItem(
                48,
                createGuiItem(
                        Material.DIAMOND_SWORD,
                        ChatColor.RED
                                + "⚔ Narzędzia i uzbrojenie",
                        ChatColor.GRAY
                                + "Pokazuje narzędzia, broń",
                        ChatColor.GRAY
                                + "i elementy pancerza."
                )
        );

        inventory.setItem(
                49,
                createGuiItem(
                        Material.BARRIER,
                        ChatColor.DARK_RED.toString()
                                + ChatColor.BOLD
                                + "Zamknij menu"
                )
        );

        inventory.setItem(
                50,
                createGuiItem(
                        Material.CHEST,
                        ChatColor.GOLD
                                + "📦 Moje oferty",
                        ChatColor.GRAY
                                + "Zarządzanie własnymi ofertami."
                )
        );

        inventory.setItem(
                51,
                createGuiItem(
                        Material.NETHER_STAR,
                        ChatColor.LIGHT_PURPLE
                                + "✨ Przedmioty specjalne",
                        ChatColor.GRAY
                                + "Pokazuje przedmioty specjalne."
                )
        );

        inventory.setItem(
                52,
                createGuiItem(
                        Material.BOOK,
                        ChatColor.WHITE
                                + "Informacje",
                        ChatColor.GRAY
                                + "Aktywne oferty: "
                                + ChatColor.YELLOW
                                + totalOffers,
                        ChatColor.GRAY
                                + "Strona: "
                                + ChatColor.YELLOW
                                + page
                                + ChatColor.GRAY
                                + "/"
                                + ChatColor.YELLOW
                                + totalPages
                )
        );

        if (page < totalPages) {

            inventory.setItem(
                    53,
                    createGuiItem(
                            Material.ARROW,
                            ChatColor.GREEN
                                    + "Następna strona »",
                            ChatColor.GRAY
                                    + "Przejdź do strony "
                                    + (page + 1)
                    )
            );
        }
    }

    private ItemStack createGuiItem(
            Material material,
            String name,
            String... loreLines
    ) {

        ItemStack item =
                new ItemStack(material);

        ItemMeta meta =
                item.getItemMeta();

        if (meta == null) {
            return item;
        }

        meta.setDisplayName(name);

        List<String> lore =
                new ArrayList<>();

        for (String line : loreLines) {
            lore.add(line);
        }

        meta.setLore(lore);

        item.setItemMeta(meta);

        return item;
    }

    private String createTitle(
            int page,
            int totalPages,
            MenuFilter filter,
            String search
    ) {

        StringBuilder title =
                new StringBuilder();

        title.append(TITLE_PREFIX)
                .append(ChatColor.GRAY)
                .append(" • Strona ")
                .append(page)
                .append("/")
                .append(totalPages);

        if (filter != null
                && filter != MenuFilter.NONE) {

            title.append(
                    ChatColor.DARK_GRAY
                            + " • "
                            + ChatColor.GRAY
                            + ChatColor.stripColor(
                            filter.getDisplayName()
                    )
            );
        }

        if (search != null
                && !search.isBlank()) {

            title.append(
                    ChatColor.DARK_GRAY
                            + " • "
                            + ChatColor.YELLOW
                            + search
            );
        }

        return title.toString();
    }

    private String formatTime(
            long expireTime
    ) {

        long difference =
                expireTime
                        - System.currentTimeMillis();

        if (difference <= 0) {
            return "Wygasło";
        }

        long days =
                difference / 86_400_000L;

        long hours =
                (difference % 86_400_000L)
                        / 3_600_000L;

        long minutes =
                (difference % 3_600_000L)
                        / 60_000L;

        if (days > 0) {

            return days + "d "
                    + hours + "h";
        }

        if (hours > 0) {

            return hours + "h "
                    + minutes + "m";
        }

        return minutes + "m";
    }
}
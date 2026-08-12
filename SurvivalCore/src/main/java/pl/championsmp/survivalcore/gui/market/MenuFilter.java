package pl.championsmp.survivalcore.gui.market;

import org.bukkit.ChatColor;

public enum MenuFilter {

    NONE(
            ChatColor.YELLOW + "▶ Wszystkie oferty",
            "Wyświetla wszystkie aktywne oferty."
    ),

    PRICE_LOWEST(
            ChatColor.GREEN + "▶ Najniższa cena",
            "Sortuje od najtańszych ofert."
    ),

    PRICE_HIGHEST(
            ChatColor.GOLD + "▶ Najwyższa cena",
            "Sortuje od najdroższych ofert."
    ),

    DATE_NEWEST(
            ChatColor.AQUA + "▶ Najnowsze",
            "Pokazuje najnowsze oferty."
    ),

    DATE_OLDEST(
            ChatColor.BLUE + "▶ Najstarsze",
            "Pokazuje najstarsze oferty."
    ),

    TOOLS(
            ChatColor.AQUA + "▶ Narzędzia",
            "Pokazuje narzędzia."
    ),

    SPECIAL(
            ChatColor.LIGHT_PURPLE + "▶ Specjalne",
            "Pokazuje przedmioty specjalne."
    ),

    NEWEST(
            ChatColor.AQUA + "▶ Najnowsze",
            "Pokazuje najnowsze oferty."
    ),

    OLDEST(
            ChatColor.BLUE + "▶ Najstarsze",
            "Pokazuje najstarsze oferty."
    ),

    HIGHEST_PRICE(
            ChatColor.GOLD + "▶ Najwyższa cena",
            "Sortuje od najdroższych ofert."
    ),

    LOWEST_PRICE(
            ChatColor.GREEN + "▶ Najniższa cena",
            "Sortuje od najtańszych ofert."
    );

    private final String displayName;
    private final String description;

    MenuFilter(
            String displayName,
            String description
    ) {
        this.displayName = displayName;
        this.description = description;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    public boolean isPriceSort() {
        return this == PRICE_LOWEST
                || this == LOWEST_PRICE
                || this == PRICE_HIGHEST
                || this == HIGHEST_PRICE;
    }

    public boolean isDateSort() {
        return this == DATE_NEWEST
                || this == NEWEST
                || this == DATE_OLDEST
                || this == OLDEST;
    }

    public MenuFilter next() {

        return switch (this) {

            case NONE ->
                    PRICE_LOWEST;

            case PRICE_LOWEST, LOWEST_PRICE ->
                    PRICE_HIGHEST;

            case PRICE_HIGHEST, HIGHEST_PRICE ->
                    DATE_NEWEST;

            case DATE_NEWEST, NEWEST ->
                    DATE_OLDEST;

            case DATE_OLDEST, OLDEST ->
                    TOOLS;

            case TOOLS ->
                    SPECIAL;

            case SPECIAL ->
                    NONE;
        };
    }
}
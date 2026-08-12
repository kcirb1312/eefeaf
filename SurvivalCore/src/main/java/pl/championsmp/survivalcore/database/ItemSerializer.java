package pl.championsmp.survivalcore.database;

import org.bukkit.inventory.ItemStack;
import org.bukkit.util.io.BukkitObjectInputStream;
import org.bukkit.util.io.BukkitObjectOutputStream;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Base64;

public final class ItemSerializer {

    private ItemSerializer() {
    }

    public static String serialize(ItemStack item) {

        if (item == null || item.getType().isAir()) {
            throw new IllegalArgumentException(
                    "Nie można zserializować pustego przedmiotu."
            );
        }

        try {

            ByteArrayOutputStream output =
                    new ByteArrayOutputStream();

            try (BukkitObjectOutputStream dataOutput =
                         new BukkitObjectOutputStream(output)) {

                dataOutput.writeObject(item.clone());
            }

            return Base64.getEncoder()
                    .encodeToString(output.toByteArray());

        } catch (Exception e) {

            throw new IllegalStateException(
                    "Nie udało się zserializować ItemStack.",
                    e
            );
        }
    }

    public static ItemStack deserialize(String data) {

        if (data == null || data.isBlank()) {
            throw new IllegalArgumentException(
                    "Dane przedmiotu są puste."
            );
        }

        try {

            byte[] bytes =
                    Base64.getDecoder().decode(data);

            try (
                    ByteArrayInputStream input =
                            new ByteArrayInputStream(bytes);

                    BukkitObjectInputStream dataInput =
                            new BukkitObjectInputStream(input)
            ) {

                Object object =
                        dataInput.readObject();

                if (!(object instanceof ItemStack item)) {
                    throw new IllegalStateException(
                            "Zserializowane dane nie zawierają ItemStack."
                    );
                }

                return item.clone();
            }

        } catch (Exception e) {

            throw new IllegalStateException(
                    "Nie udało się zdeserializować ItemStack.",
                    e
            );
        }
    }
}
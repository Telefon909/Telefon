package com.telefon;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/** Tiklanabilir sandik menusu. */
public class Screen implements InventoryHolder {
    private final Inventory inv;
    private final Map<Integer, Consumer<Player>> actions = new HashMap<>();
    /** Aciksa her saniye calisir (canli ekran). */
    public Consumer<Player> live;

    private static final String[][] BG = {
        {"Telefon", "\uE000"}, {"Banka", "\uE001"}, {"Market", "\uE002"}, {"Maden", "\uE003"},
        {"Mesaj", "\uE004"}, {"Gelen", "\uE004"}, {"Saat", "\uE005"}, {"Not", "\uE006"}, {"Konum", "\uE006"},
        {"İlan", "\uE007"}, {"Tüm İlan", "\uE007"}, {"Ayarlar", "\uE008"}
    };

    private static String bgFor(String plainTitle) {
        for (String[] b : BG) if (plainTitle.startsWith(b[0])) return b[1];
        return "\uE009";
    }

    public Screen(String title, int rows) {
        this(title, rows, null);
    }

    public Screen(String title, int rows, String glyphOverride) {
        if (TelefonPlugin.I.packMode) {
            String plain = Util.plain(Util.c(title));
            String glyph = glyphOverride != null ? glyphOverride : bgFor(plain);
            Component t = Component.text("\uF808" + glyph, NamedTextColor.WHITE).font(Key.key("telefon", "gui"));
            this.inv = Bukkit.createInventory(this, 54, t);
        } else {
            this.inv = Bukkit.createInventory(this, rows * 9, Util.c(title));
        }
    }

    /** Tum esyalari ve tiklama islemlerini siler. */
    public Screen clear() {
        inv.clear();
        actions.clear();
        return this;
    }

    public Screen set(int slot, ItemStack item, Consumer<Player> action) {
        if (slot < 0 || slot >= inv.getSize()) return this;
        inv.setItem(slot, item);
        if (action != null) actions.put(slot, action);
        else actions.remove(slot);
        return this;
    }

    /** Bos yerleri verilen esyayla doldurur (duvar kagidi). */
    public Screen fill(Material m) {
        ItemStack pane = Util.filler(m);
        for (int i = 0; i < inv.getSize(); i++) {
            if (inv.getItem(i) == null) inv.setItem(i, pane);
        }
        return this;
    }

    public Consumer<Player> action(int slot) {
        return actions.get(slot);
    }

    public int size() {
        return inv.getSize();
    }

    public void open(Player p) {
        p.openInventory(inv);
    }

    @Override
    public Inventory getInventory() {
        return inv;
    }
}

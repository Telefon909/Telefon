package com.telefon;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/** Kucuk yardimci fonksiyonlar. */
public final class Util {
    private static final LegacyComponentSerializer LEG = LegacyComponentSerializer.legacySection();

    private Util() {}

    /** "§a..." renk kodlu yaziyi Component'e cevirir (italik kapali). */
    public static Component c(String s) {
        return LEG.deserialize(s).decoration(TextDecoration.ITALIC, false);
    }

    public static String plain(Component comp) {
        return PlainTextComponentSerializer.plainText().serialize(comp);
    }

    /** 1234567 -> 1.234.567 */
    public static String fmt(long n) {
        String s = Long.toString(Math.abs(n));
        StringBuilder sb = new StringBuilder();
        int cnt = 0;
        for (int i = s.length() - 1; i >= 0; i--) {
            sb.append(s.charAt(i));
            cnt++;
            if (cnt % 3 == 0 && i > 0) sb.append('.');
        }
        if (n < 0) sb.append('-');
        return sb.reverse().toString();
    }

    public static ItemStack item(Material m, String name, String... lore) {
        return item(m, 1, name, lore);
    }

    public static ItemStack item(Material m, int amount, String name, String... lore) {
        ItemStack it = new ItemStack(m, Math.max(1, Math.min(64, amount)));
        ItemMeta meta = it.getItemMeta();
        if (meta != null) {
            meta.displayName(c(name));
            if (lore.length > 0) {
                List<Component> l = new ArrayList<>();
                for (String line : lore) l.add(c(line));
                meta.lore(l);
            }
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
            it.setItemMeta(meta);
        }
        return it;
    }

    /** DIAMOND_SWORD -> Diamond Sword */
    public static String pretty(Material m) {
        String[] parts = m.name().toLowerCase().split("_");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));
        }
        return sb.toString();
    }

    /** Esyanin gosterilecek adi (ozel ismi varsa o). */
    public static String itemName(ItemStack it) {
        ItemMeta meta = it.getItemMeta();
        if (meta != null && meta.hasDisplayName() && meta.displayName() != null) {
            return plain(meta.displayName());
        }
        return pretty(it.getType());
    }

    /** Uzun yaziyi satirlara boler (lore icin). */
    public static List<String> wrap(String text, int width, String prefix) {
        List<String> out = new ArrayList<>();
        if (text == null || text.isEmpty()) return out;
        for (String para : text.split("\n")) {
            StringBuilder line = new StringBuilder();
            for (String word : para.split(" ")) {
                if (line.length() + word.length() + 1 > width && line.length() > 0) {
                    out.add(prefix + line);
                    line = new StringBuilder();
                }
                if (line.length() > 0) line.append(' ');
                line.append(word);
            }
            if (line.length() > 0) out.add(prefix + line);
        }
        return out;
    }

    /** Esyanin kopyasini alir, mevcut aciklamanin altina satirlar ekler. */
    public static ItemStack withLore(ItemStack base, String... extra) {
        ItemStack it = base.clone();
        ItemMeta m = it.getItemMeta();
        if (m == null) return it;
        List<Component> l = new ArrayList<>();
        List<Component> old = m.lore();
        if (old != null) l.addAll(old);
        for (String e : extra) l.add(c(e));
        m.lore(l);
        it.setItemMeta(m);
        return it;
    }

    /** Kaynak paketi varsa ozel ikon, yoksa verilen yedek esya. */
    public static ItemStack icon(String model, Material fallback, String name, String... lore) {
        if (!TelefonPlugin.I.packMode) return item(fallback, name, lore);
        ItemStack it = item(Material.PAPER, name, lore);
        ItemMeta m = it.getItemMeta();
        m.setItemModel(new NamespacedKey("telefon", model));
        it.setItemMeta(m);
        return it;
    }

    /** Gorunmez dolgu (paket varsa) ya da cam panel. */
    public static ItemStack filler(Material fallback) {
        if (!TelefonPlugin.I.packMode) return item(fallback, " ");
        ItemStack it = new ItemStack(Material.PAPER);
        ItemMeta m = it.getItemMeta();
        m.setItemModel(new NamespacedKey("telefon", "filler"));
        m.displayName(Component.text(" "));
        m.setHideTooltip(true);
        it.setItemMeta(m);
        return it;
    }
}

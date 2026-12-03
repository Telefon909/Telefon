package com.telefon;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.*;

/** Tum veriler (para, mesaj, not, ilan, ayar) burada tutulur ve data.yml'e yazilir. */
public class Store {
    public static class Note {
        public String title;
        public String body;
        public Note(String t, String b) { this.title = t; this.body = b; }
    }

    public static class Msg {
        public String from;
        public String text;
        public long time;
        public boolean read;
        public Msg(String from, String text, long time, boolean read) {
            this.from = from; this.text = text; this.time = time; this.read = read;
        }
    }

    public static class Settings {
        public boolean notify = true;
        public int ring = 0;
        public int wall = 0;
    }

    public static class Listing {
        public String id;
        public UUID owner;
        public String ownerName;
        public ItemStack item;
        public long price;
        public long created;
        public long expires;
    }

    private final File file;
    public final Map<UUID, Long> money = new HashMap<>();
    public final Map<UUID, String> names = new HashMap<>();
    public final Map<UUID, List<Note>> notes = new HashMap<>();
    public final Map<UUID, List<Msg>> inbox = new HashMap<>();
    public final Map<UUID, Settings> settings = new HashMap<>();
    public final List<Listing> listings = new ArrayList<>();
    public final Map<UUID, List<ItemStack>> pending = new HashMap<>();
    public boolean dirty = false;

    public Store(File file) {
        this.file = file;
    }

    // ---------------- Para ----------------
    public long getMoney(UUID id) {
        return money.getOrDefault(id, 0L);
    }

    public void setMoney(UUID id, long v) {
        money.put(id, Math.max(0L, v));
        dirty = true;
    }

    public void addMoney(UUID id, long delta) {
        setMoney(id, getMoney(id) + delta);
    }

    // ---------------- Oyuncu adlari ----------------
    public void remember(UUID id, String name) {
        if (!name.equals(names.get(id))) {
            names.put(id, name);
            dirty = true;
        }
    }

    public UUID findByName(String name) {
        for (Map.Entry<UUID, String> e : names.entrySet()) {
            if (e.getValue().equalsIgnoreCase(name)) return e.getKey();
        }
        return null;
    }

    public String nameOf(UUID id) {
        return names.getOrDefault(id, "?");
    }

    // ---------------- Ayar / not / mesaj ----------------
    public Settings settings(UUID id) {
        return settings.computeIfAbsent(id, k -> new Settings());
    }

    public List<Note> notes(UUID id) {
        return notes.computeIfAbsent(id, k -> new ArrayList<>());
    }

    public List<Msg> inbox(UUID id) {
        return inbox.computeIfAbsent(id, k -> new ArrayList<>());
    }

    public void addPending(UUID id, ItemStack item) {
        pending.computeIfAbsent(id, k -> new ArrayList<>()).add(item);
        dirty = true;
    }

    // ---------------- Kaydet / yukle ----------------
    private static String enc(ItemStack it) {
        return Base64.getEncoder().encodeToString(it.serializeAsBytes());
    }

    private static ItemStack dec(String s) {
        return ItemStack.deserializeBytes(Base64.getDecoder().decode(s));
    }

    public void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Map.Entry<UUID, Long> e : money.entrySet()) y.set("money." + e.getKey(), e.getValue());
        for (Map.Entry<UUID, String> e : names.entrySet()) y.set("names." + e.getKey(), e.getValue());
        for (Map.Entry<UUID, Settings> e : settings.entrySet()) {
            String p = "settings." + e.getKey();
            y.set(p + ".notify", e.getValue().notify);
            y.set(p + ".ring", e.getValue().ring);
            y.set(p + ".wall", e.getValue().wall);
        }
        for (Map.Entry<UUID, List<Note>> e : notes.entrySet()) {
            List<Map<String, Object>> list = new ArrayList<>();
            for (Note n : e.getValue()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("t", n.title);
                m.put("b", n.body);
                list.add(m);
            }
            y.set("notes." + e.getKey(), list);
        }
        for (Map.Entry<UUID, List<Msg>> e : inbox.entrySet()) {
            List<Map<String, Object>> list = new ArrayList<>();
            for (Msg n : e.getValue()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("from", n.from);
                m.put("text", n.text);
                m.put("time", n.time);
                m.put("read", n.read);
                list.add(m);
            }
            y.set("inbox." + e.getKey(), list);
        }
        int i = 0;
        for (Listing l : listings) {
            String p = "listings." + (i++);
            y.set(p + ".id", l.id);
            y.set(p + ".owner", l.owner.toString());
            y.set(p + ".ownerName", l.ownerName);
            y.set(p + ".price", l.price);
            y.set(p + ".created", l.created);
            y.set(p + ".expires", l.expires);
            y.set(p + ".item", enc(l.item));
        }
        for (Map.Entry<UUID, List<ItemStack>> e : pending.entrySet()) {
            List<String> list = new ArrayList<>();
            for (ItemStack it : e.getValue()) list.add(enc(it));
            y.set("pending." + e.getKey(), list);
        }
        try {
            File parent = file.getParentFile();
            if (parent != null) parent.mkdirs();
            y.save(file);
            dirty = false;
        } catch (IOException ex) {
            ex.printStackTrace();
        }
    }

    public void load() {
        if (!file.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection sec = y.getConfigurationSection("money");
        if (sec != null) for (String k : sec.getKeys(false)) money.put(UUID.fromString(k), sec.getLong(k));
        sec = y.getConfigurationSection("names");
        if (sec != null) for (String k : sec.getKeys(false)) names.put(UUID.fromString(k), sec.getString(k, "?"));
        sec = y.getConfigurationSection("settings");
        if (sec != null) {
            for (String k : sec.getKeys(false)) {
                Settings s = new Settings();
                s.notify = sec.getBoolean(k + ".notify", true);
                s.ring = sec.getInt(k + ".ring", 0);
                s.wall = sec.getInt(k + ".wall", 0);
                settings.put(UUID.fromString(k), s);
            }
        }
        sec = y.getConfigurationSection("notes");
        if (sec != null) {
            for (String k : sec.getKeys(false)) {
                List<Note> list = new ArrayList<>();
                for (Map<?, ?> m : sec.getMapList(k)) {
                    list.add(new Note(String.valueOf(m.get("t")), String.valueOf(m.get("b"))));
                }
                notes.put(UUID.fromString(k), list);
            }
        }
        sec = y.getConfigurationSection("inbox");
        if (sec != null) {
            for (String k : sec.getKeys(false)) {
                List<Msg> list = new ArrayList<>();
                for (Map<?, ?> m : sec.getMapList(k)) {
                    long time = m.get("time") instanceof Number n ? n.longValue() : 0L;
                    boolean read = m.get("read") instanceof Boolean b && b;
                    list.add(new Msg(String.valueOf(m.get("from")), String.valueOf(m.get("text")), time, read));
                }
                inbox.put(UUID.fromString(k), list);
            }
        }
        sec = y.getConfigurationSection("listings");
        if (sec != null) {
            for (String k : sec.getKeys(false)) {
                try {
                    Listing l = new Listing();
                    l.id = sec.getString(k + ".id", k);
                    l.owner = UUID.fromString(sec.getString(k + ".owner", ""));
                    l.ownerName = sec.getString(k + ".ownerName", "?");
                    l.price = sec.getLong(k + ".price");
                    l.created = sec.getLong(k + ".created");
                    l.expires = sec.getLong(k + ".expires");
                    l.item = dec(sec.getString(k + ".item", ""));
                    listings.add(l);
                } catch (Exception ex) {
                    ex.printStackTrace();
                }
            }
        }
        sec = y.getConfigurationSection("pending");
        if (sec != null) {
            for (String k : sec.getKeys(false)) {
                List<ItemStack> list = new ArrayList<>();
                for (String s : sec.getStringList(k)) {
                    try {
                        list.add(dec(s));
                    } catch (Exception ex) {
                        ex.printStackTrace();
                    }
                }
                pending.put(UUID.fromString(k), list);
            }
        }
    }
}

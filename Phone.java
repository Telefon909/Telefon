package com.telefon;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** Telefonun tum uygulamalari ve ekranlari. */
public final class Phone {
    public static final String CUR = "$";
    public static final int LISTING_MIN = 20;
    public static final int MAX_LISTINGS = 5;
    public static final int MAX_TOTAL_LISTINGS = 80;

    private Phone() {}

    private static Store st() {
        return TelefonPlugin.I.store;
    }

    // ------------------------------------------------------------------
    // FIYATLAR (buradan degistirebilirsin)
    // ------------------------------------------------------------------
    public record Price(String name, long price) {}

    /** Maden Sat: oyuncunun kazandigi (tanesi) */
    public static final Map<Material, Price> SELL = new LinkedHashMap<>();
    /** Market: oyuncunun odedigi (tanesi) */
    public static final Map<Material, Price> BUY = new LinkedHashMap<>();

    static {
        SELL.put(Material.COAL, new Price("Kömür", 2));
        SELL.put(Material.RAW_COPPER, new Price("Ham Bakır", 1));
        SELL.put(Material.COPPER_INGOT, new Price("Bakır Külçe", 2));
        SELL.put(Material.RAW_IRON, new Price("Ham Demir", 6));
        SELL.put(Material.IRON_INGOT, new Price("Demir Külçe", 10));
        SELL.put(Material.RAW_GOLD, new Price("Ham Altın", 5));
        SELL.put(Material.GOLD_INGOT, new Price("Altın Külçe", 8));
        SELL.put(Material.LAPIS_LAZULI, new Price("Lapis Lazuli", 2));
        SELL.put(Material.REDSTONE, new Price("Kızıltaş", 1));
        SELL.put(Material.QUARTZ, new Price("Kuvars", 4));
        SELL.put(Material.AMETHYST_SHARD, new Price("Ametist Parçası", 3));
        SELL.put(Material.EMERALD, new Price("Zümrüt", 30));
        SELL.put(Material.DIAMOND, new Price("Elmas", 50));
        SELL.put(Material.ANCIENT_DEBRIS, new Price("Antik Kalıntı", 100));
        SELL.put(Material.NETHERITE_SCRAP, new Price("Netherite Hurdası", 150));
        SELL.put(Material.NETHERITE_INGOT, new Price("Netherite Külçe", 700));

        BUY.put(Material.TNT, new Price("TNT", 50));
        BUY.put(Material.COAL, new Price("Kömür", 6));
        BUY.put(Material.IRON_INGOT, new Price("Demir Külçe", 12));
        BUY.put(Material.GOLD_INGOT, new Price("Altın Külçe", 25));
        BUY.put(Material.DIAMOND, new Price("Elmas", 120));
        BUY.put(Material.REDSTONE, new Price("Kızıltaş", 6));
        BUY.put(Material.ENDER_PEARL, new Price("Ender İncisi", 60));
        BUY.put(Material.GOLDEN_APPLE, new Price("Altın Elma", 150));
        BUY.put(Material.COOKED_BEEF, new Price("Pişmiş Biftek", 8));
        BUY.put(Material.OAK_LOG, new Price("Meşe Odunu", 4));
    }

    private static final Material[] WALLS = {
        Material.LIGHT_BLUE_STAINED_GLASS_PANE,
        Material.PINK_STAINED_GLASS_PANE,
        Material.PURPLE_STAINED_GLASS_PANE
    };
    private static final String[] WALL_NAMES = {"Mavi", "Pembe", "Mor"};

    private static final Sound[] RINGS = {
        Sound.BLOCK_NOTE_BLOCK_BELL,
        Sound.ENTITY_EXPERIENCE_ORB_PICKUP,
        Sound.BLOCK_NOTE_BLOCK_PLING,
        Sound.ENTITY_PLAYER_LEVELUP,
        Sound.ENTITY_VILLAGER_YES
    };
    private static final String[] RING_NAMES = {"Zil", "Orb", "Pling", "Seviye", "Köylü"};

    // ------------------------------------------------------------------
    // Yardimcilar
    // ------------------------------------------------------------------
    private static void msg(Player p, String text) {
        p.sendMessage(Util.c("§b[Telefon] §f" + text));
    }

    private static void backBtn(Screen s, int slot, Consumer<Player> to) {
        int sl = TelefonPlugin.I.packMode ? 49 : slot;
        s.set(sl, Util.icon("back", Material.ARROW, "§c« Geri"), to);
    }

    /** Her saniye kendini yenileyen (canli) ekran acar. */
    private static void live(Player viewer, String title, int rows, BiConsumer<Screen, Player> build) {
        Screen s = new Screen(title, rows);
        s.live = pl -> {
            s.clear();
            build.accept(s, pl);
        };
        s.live.accept(viewer);
        s.open(viewer);
    }

    private static String trim(String s, int max) {
        if (s == null) return "";
        s = s.trim();
        return s.length() > max ? s.substring(0, max) : s;
    }

    public static void giveItem(Player p, ItemStack item) {
        Map<Integer, ItemStack> left = p.getInventory().addItem(item.clone());
        for (ItemStack r : left.values()) {
            p.getWorld().dropItemNaturally(p.getLocation(), r);
        }
    }

    private static void giveMaterial(Player p, Material m, long amount) {
        long left = amount;
        int max = Math.max(1, m.getMaxStackSize());
        while (left > 0) {
            int n = (int) Math.min(max, left);
            left -= n;
            giveItem(p, new ItemStack(m, n));
        }
    }

    public static void ring(Player p) {
        Store.Settings se = st().settings(p.getUniqueId());
        Sound snd = RINGS[Math.floorMod(se.ring, RINGS.length)];
        p.playSound(p.getLocation(), snd, 1f, 1f);
    }

    /** Mesaj birakir, alici cevrimiciyse bildirim verir. */
    public static void deliver(UUID to, String from, String text) {
        List<Store.Msg> box = st().inbox(to);
        box.add(new Store.Msg(from, text, System.currentTimeMillis(), false));
        while (box.size() > 30) box.remove(0);
        st().dirty = true;
        Player p = Bukkit.getPlayer(to);
        if (p != null && st().settings(to).notify) {
            String t = text.length() > 40 ? text.substring(0, 40) : text;
            p.sendActionBar(Util.c("§b[Telefon] §f" + from + ": §7" + t));
            ring(p);
        }
    }

    /** Sohbetten yazi alir (menu kapanir). */
    public static void ask(Player p, String info, BiConsumer<Player, String> ok, Consumer<Player> cancel) {
        p.closeInventory();
        p.sendMessage(Util.c("§e[Telefon] §f" + info));
        p.sendMessage(Util.c("§7(60 saniye içinde sohbete yaz. Vazgeçmek için §ciptal§7 yaz.)"));
        TelefonPlugin.I.registerPrompt(p.getUniqueId(), ok, cancel);
    }

    // ------------------------------------------------------------------
    // ANA EKRAN
    // ------------------------------------------------------------------
    public static void home(Player p) {
        UUID id = p.getUniqueId();
        Store.Settings se = st().settings(id);
        Screen s = new Screen("§l§9Telefon", 3, new String[]{"\uE000", "\uE00A", "\uE00B"}[Math.floorMod(se.wall, 3)]);
        s.fill(WALLS[Math.floorMod(se.wall, WALLS.length)]);

        s.set(10, Util.icon("app_bank", Material.GOLD_INGOT, "§6§lBanka", "§7Bakiye ve para gönder"), Phone::bank);
        s.set(12, Util.icon("app_market", Material.EMERALD, "§e§lMarket", "§7Eşya satın al"), Phone::market);
        s.set(14, Util.icon("app_sell", Material.DIAMOND_PICKAXE, "§2§lMaden Sat", "§7Madenlerini para yap"), Phone::sell);
        s.set(19, Util.icon("app_clock", Material.CLOCK, "§d§lSaat ve Hava", "§7Saat, hava, konum"), Phone::clockWeather);
        s.set(21, Util.icon("app_notes", Material.WRITABLE_BOOK, "§e§lNotlar", "§7Not ve konum kaydet"), Phone::notes);
        s.set(23, Util.icon("app_list", Material.NAME_TAG, "§c§lİlanlar", "§7Eşya sat ve al"), Phone::listingsMenu);
        s.set(25, Util.icon("app_settings", Material.COMPARATOR, "§7§lAyarlar", "§7Zil, bildirim, duvar kağıdı"), Phone::settings);
        s.set(16, Util.icon("app_msg", Material.PAPER, "§a§lMesaj"), Phone::messages);

        final int[] tick = {0};
        final Material[] shimmer = {Material.LIGHT_BLUE_STAINED_GLASS_PANE, Material.CYAN_STAINED_GLASS_PANE,
                Material.WHITE_STAINED_GLASS_PANE, Material.CYAN_STAINED_GLASS_PANE};
        s.live = pl -> {
            World w = pl.getWorld();
            long t = w.getTime();
            int hour = (int) ((t / 1000 + 6) % 24);
            int min = (int) ((t % 1000) * 60 / 1000);
            long day = w.getFullTime() / 24000 + 1;
            long bal = st().getMoney(pl.getUniqueId());
            String colon = (tick[0] % 2 == 0) ? ":" : " ";
            String weather = w.isThundering() ? "Fırtına" : (w.hasStorm() ? "Yağmurlu" : "Açık");
            s.set(4, Util.item(Material.CLOCK, String.format("§l§b%02d%s%02d", hour, colon, min),
                    "§7Gün " + day, "§7Hava: " + weather, "§7Bakiye: §a" + Util.fmt(bal) + " " + CUR), null);
            long unread = st().inbox(pl.getUniqueId()).stream().filter(m -> !m.read).count();
            s.set(16, Util.icon("app_msg", unread > 0 ? Material.FILLED_MAP : Material.PAPER,
                    "§a§lMesaj" + (unread > 0 ? " §c(" + unread + " yeni)" : ""),
                    "§7Oyunculara mesaj gönder"), Phone::messages);
            // Duvar kagidi kenarlarinda hafif parilti
            Material base = WALLS[Math.floorMod(st().settings(pl.getUniqueId()).wall, WALLS.length)];
            int[] edge = {0, 8, 18, 26, 1, 7, 9, 17};
            for (int i = 0; i < edge.length && !TelefonPlugin.I.packMode; i++) {
                Material m = ((tick[0] + i) % 4 == 0) ? shimmer[(tick[0] / 4) % shimmer.length] : base;
                s.getInventory().setItem(edge[i], Util.item(m, " "));
            }
            tick[0]++;
        };
        s.live.accept(p);
        s.open(p);
    }

    // ------------------------------------------------------------------
    // TUS TAKIMI
    // ------------------------------------------------------------------
    private static long keyValue(StringBuilder sb, long max) {
        if (sb.length() == 0) return 0;
        long v;
        try {
            v = Long.parseLong(sb.toString());
        } catch (NumberFormatException e) {
            v = 0;
        }
        return Math.min(v, max);
    }

    public static void keypad(Player p, String title, String prompt, String unit, long max,
                              BiConsumer<Player, Long> done, Consumer<Player> cancel) {
        final long mx = Math.max(1, max);
        final StringBuilder sb = new StringBuilder();
        final Screen s = new Screen("§l§1" + title, 5);
        s.fill(Material.GRAY_STAINED_GLASS_PANE);
        final Runnable render = () -> s.set(4, Util.item(Material.PAPER,
                "§l§1" + Util.fmt(keyValue(sb, mx)) + " " + unit, "§8" + prompt, "§8en fazla " + Util.fmt(mx)), null);
        render.run();

        int[] digitSlots = {38, 10, 11, 12, 19, 20, 21, 28, 29, 30}; // 0..9
        for (int d = 0; d <= 9; d++) {
            final int digit = d;
            s.set(digitSlots[d], Util.icon("key_" + d, Material.STONE_BUTTON, "§f§l" + d), pp -> {
                if (sb.length() < 9) {
                    sb.append(digit);
                    while (sb.length() > 1 && sb.charAt(0) == '0') sb.deleteCharAt(0);
                }
                render.run();
            });
        }
        s.set(37, Util.icon("key_del", Material.ORANGE_CONCRETE, "§6Sil"), pp -> {
            if (sb.length() > 0) sb.deleteCharAt(sb.length() - 1);
            render.run();
        });
        s.set(32, Util.icon("key_clear", Material.YELLOW_CONCRETE, "§eTemizle"), pp -> {
            sb.setLength(0);
            render.run();
        });
        s.set(23, Util.icon("key_all", Material.LIGHT_BLUE_CONCRETE, "§bHepsi", "§8En yüksek değeri yazar"), pp -> {
            sb.setLength(0);
            sb.append(mx);
            render.run();
        });
        s.set(39, Util.icon("key_ok", Material.LIME_CONCRETE, "§a§lTamam"), pp -> {
            long v = keyValue(sb, mx);
            if (v >= 1) done.accept(pp, v);
        });
        s.set(14, Util.icon("key_cancel", Material.RED_CONCRETE, "§c§lİptal"), cancel);
        s.open(p);
    }

    // ------------------------------------------------------------------
    // KISI SECME
    // ------------------------------------------------------------------
    private static void pickPlayer(Player p, String prompt, Consumer<Player> back, BiConsumer<Player, UUID> onPick) {
        UUID me = p.getUniqueId();
        List<UUID> ids = new ArrayList<>();
        for (UUID u : st().names.keySet()) if (!u.equals(me)) ids.add(u);
        if (ids.isEmpty()) {
            msg(p, "§cKayıtlı başka oyuncu yok. Diğer oyuncuların bir kere sunucuya girmesi lazım.");
            back.accept(p);
            return;
        }
        ids.sort((a, b) -> {
            boolean oa = Bukkit.getPlayer(a) != null;
            boolean ob = Bukkit.getPlayer(b) != null;
            if (oa != ob) return oa ? -1 : 1;
            return st().nameOf(a).compareToIgnoreCase(st().nameOf(b));
        });
        Screen s = new Screen("§l§1Kişi seç", 6);
        s.fill(Material.GRAY_STAINED_GLASS_PANE);
        for (int i = 0; i < ids.size() && i < 45; i++) {
            final UUID id = ids.get(i);
            boolean online = Bukkit.getPlayer(id) != null;
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            if (head.getItemMeta() instanceof SkullMeta sm) {
                sm.setOwningPlayer(Bukkit.getOfflinePlayer(id));
                sm.displayName(Util.c((online ? "§a" : "§7") + st().nameOf(id)));
                sm.lore(List.of(Util.c(online ? "§2çevrimiçi" : "§8çevrimdışı")));
                head.setItemMeta(sm);
            }
            s.set(i, head, pp -> onPick.accept(pp, id));
        }
        s.set(45, Util.item(Material.PAPER, "§8" + prompt), null);
        backBtn(s, 49, back);
        s.open(p);
    }

    // ------------------------------------------------------------------
    // BANKA
    // ------------------------------------------------------------------
    public static void bank(Player viewer) {
        live(viewer, "§l§1Banka", 3, (s, p) -> {
            UUID id = p.getUniqueId();
            s.fill(Material.BLUE_STAINED_GLASS_PANE);
            s.set(4, Util.icon("app_bank", Material.GOLD_INGOT, "§6Bakiyen", "§a" + Util.fmt(st().getMoney(id)) + " " + CUR), null);
            s.set(13, Util.icon("send", Material.PAPER, "§aPara Gönder", "§7Bir oyuncu seç, miktarı gir"), Phone::sendMoney);
            backBtn(s, 22, Phone::home);
        });
    }

    private static void sendMoney(Player p) {
        pickPlayer(p, "Para göndereceğin kişi", Phone::bank, (pp, target) -> {
            long bal = st().getMoney(pp.getUniqueId());
            if (bal < 1) {
                msg(pp, "§cGönderecek paran yok.");
                bank(pp);
                return;
            }
            keypad(pp, "Para Gönder", st().nameOf(target) + " kişisine", CUR, bal, (p2, amt) -> {
                long b = st().getMoney(p2.getUniqueId());
                if (amt > b) {
                    msg(p2, "§cYeterli bakiye yok.");
                    bank(p2);
                    return;
                }
                st().addMoney(p2.getUniqueId(), -amt);
                st().addMoney(target, amt);
                deliver(target, p2.getName(), Util.fmt(amt) + " " + CUR + " gönderdi.");
                msg(p2, "§a" + st().nameOf(target) + " kişisine " + Util.fmt(amt) + " " + CUR + " gönderildi.");
                bank(p2);
            }, Phone::bank);
        });
    }

    // ------------------------------------------------------------------
    // MARKET
    // ------------------------------------------------------------------
    public static void market(Player viewer) {
        live(viewer, "§l§6Market", 4, (s, p) -> {
            s.fill(Material.ORANGE_STAINED_GLASS_PANE);
            s.set(4, Util.icon("app_market", Material.EMERALD, "§6Bakiyen", "§a" + Util.fmt(st().getMoney(p.getUniqueId())) + " " + CUR), null);
            int[] pos = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};
            int i = 0;
            for (Map.Entry<Material, Price> e : BUY.entrySet()) {
                if (i >= pos.length) break;
                final Material mat = e.getKey();
                final Price pr = e.getValue();
                s.set(pos[i++], Util.item(mat, "§e" + pr.name(), "§2" + Util.fmt(pr.price()) + " " + CUR + " / adet", "§8Tıkla ve adet seç"),
                        pp -> buy(pp, mat, pr));
            }
            backBtn(s, 31, Phone::home);
        });
    }

    private static void buy(Player p, Material mat, Price pr) {
        long bal = st().getMoney(p.getUniqueId());
        long maxAff = bal / pr.price();
        if (maxAff < 1) {
            msg(p, "§cYetersiz bakiye. Tanesi " + Util.fmt(pr.price()) + " " + CUR);
            market(p);
            return;
        }
        keypad(p, pr.name(), "Tanesi " + Util.fmt(pr.price()) + " " + CUR, "adet", Math.min(2304, maxAff), (pp, n) -> {
            long cost = n * pr.price();
            if (cost > st().getMoney(pp.getUniqueId())) {
                msg(pp, "§cYetersiz bakiye.");
                market(pp);
                return;
            }
            st().addMoney(pp.getUniqueId(), -cost);
            giveMaterial(pp, mat, n);
            pp.playSound(pp.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1f);
            msg(pp, "§a" + n + "x " + pr.name() + " aldın. §7(-" + Util.fmt(cost) + " " + CUR + ")");
            market(pp);
        }, Phone::market);
    }

    // ------------------------------------------------------------------
    // MADEN SAT
    // ------------------------------------------------------------------
    private static boolean sellable(ItemStack it) {
        return it != null && SELL.containsKey(it.getType()) && !it.hasItemMeta();
    }

    public static void sell(Player viewer) {
        live(viewer, "§l§2Maden Sat", 5, (s, p) -> {
            Map<Material, Integer> counts = new LinkedHashMap<>();
            for (ItemStack it : p.getInventory().getContents()) {
                if (sellable(it)) counts.merge(it.getType(), it.getAmount(), Integer::sum);
            }
            s.fill(Material.GREEN_STAINED_GLASS_PANE);
            long total = 0;
            int[] pos = new int[21];
            int k = 0;
            for (int row = 1; row <= 3; row++) for (int col = 1; col <= 7; col++) pos[k++] = row * 9 + col;
            int i = 0;
            for (Map.Entry<Material, Integer> e : counts.entrySet()) {
                Price pr = SELL.get(e.getKey());
                long sub = pr.price() * e.getValue();
                total += sub;
                if (i < pos.length) {
                    s.set(pos[i++], Util.item(e.getKey(), Math.min(64, e.getValue()), "§f" + pr.name() + " x" + e.getValue(),
                            "§2" + Util.fmt(sub) + " " + CUR), null);
                }
            }
            if (counts.isEmpty()) {
                s.set(22, Util.item(Material.BARRIER, "§cÇantanda satılacak maden yok"), null);
            } else {
                s.set(4, Util.icon("app_sell", Material.GOLD_BLOCK, "§6Toplam: §a" + Util.fmt(total) + " " + CUR), null);
                s.set(40, Util.icon("key_ok", Material.EMERALD_BLOCK, "§a§lHepsini Sat", "§7Kazanç: §2" + Util.fmt(total) + " " + CUR),
                        pp -> sellAll(pp));
            }
            backBtn(s, 44, Phone::home);
        });
    }

    private static void sellAll(Player p) {
        PlayerInventory inv = p.getInventory();
        ItemStack[] contents = inv.getContents();
        long gain = 0;
        for (int i = 0; i < contents.length; i++) {
            ItemStack it = contents[i];
            if (sellable(it)) {
                gain += SELL.get(it.getType()).price() * it.getAmount();
                inv.setItem(i, null);
            }
        }
        st().addMoney(p.getUniqueId(), gain);
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
        msg(p, "§aSatış tamam! §l+" + Util.fmt(gain) + " " + CUR);
        sell(p);
    }

    // ------------------------------------------------------------------
    // MESAJLAR
    // ------------------------------------------------------------------
    public static void messages(Player viewer) {
        live(viewer, "§l§aMesajlar", 3, (s, p) -> {
            List<Store.Msg> box = st().inbox(p.getUniqueId());
            long unread = box.stream().filter(m -> !m.read).count();
            s.fill(Material.LIME_STAINED_GLASS_PANE);
            s.set(11, Util.icon("send", Material.PAPER, "§aYeni Mesaj", "§7Bir oyuncuya mesaj yaz"), Phone::newMessage);
            s.set(13, Util.icon("inbox", Material.CHEST, "§eGelen Kutusu", "§7" + box.size() + " mesaj" + (unread > 0 ? ", §c" + unread + " yeni" : "")),
                    Phone::inbox);
            s.set(15, Util.icon("trash", Material.LAVA_BUCKET, "§cKutuyu Boşalt"), pp -> {
                st().inbox(pp.getUniqueId()).clear();
                st().dirty = true;
                messages(pp);
            });
            backBtn(s, 22, Phone::home);
        });
    }

    private static void newMessage(Player p) {
        pickPlayer(p, "Mesaj göndereceğin kişi", Phone::messages, (pp, target) ->
                ask(pp, st().nameOf(target) + " kişisine mesajını sohbete yaz.", (p2, text) -> {
                    String t = trim(text, 200);
                    if (t.isEmpty()) {
                        msg(p2, "§cBoş mesaj gönderilmez.");
                    } else {
                        deliver(target, p2.getName(), t);
                        msg(p2, "§a" + st().nameOf(target) + " kişisine gönderildi.");
                    }
                    messages(p2);
                }, Phone::messages));
    }

    private static void inbox(Player p) {
        List<Store.Msg> box = st().inbox(p.getUniqueId());
        Screen s = new Screen("§l§eGelen Kutusu", 6);
        s.fill(Material.GRAY_STAINED_GLASS_PANE);
        int shown = 0;
        for (int i = box.size() - 1; i >= 0 && shown < 45; i--, shown++) {
            Store.Msg m = box.get(i);
            List<String> lines = new ArrayList<>(Util.wrap(m.text, 32, m.read ? "§7" : "§f"));
            long mins = Math.max(0, (System.currentTimeMillis() - m.time) / 60000);
            lines.add("§8" + mins + " dk önce");
            s.set(shown, Util.item(m.read ? Material.PAPER : Material.FILLED_MAP, (m.read ? "§7" : "§e§l") + m.from,
                    lines.toArray(new String[0])), null);
        }
        if (box.isEmpty()) s.set(22, Util.item(Material.BARRIER, "§7Mesaj yok"), null);
        for (Store.Msg m : box) m.read = true;
        st().dirty = true;
        backBtn(s, 49, Phone::messages);
        s.open(p);
    }

    // ------------------------------------------------------------------
    // SAAT VE HAVA
    // ------------------------------------------------------------------
    private static String dimName(World w) {
        return switch (w.getEnvironment()) {
            case NORMAL -> "Ana Dünya";
            case NETHER -> "Nether";
            case THE_END -> "End";
            default -> w.getName();
        };
    }

    public static void clockWeather(Player viewer) {
        live(viewer, "§l§dSaat ve Hava", 3, (s, p) -> {
            World w = p.getWorld();
            long t = w.getTime();
            int hour = (int) ((t / 1000 + 6) % 24);
            int min = (int) ((t % 1000) * 60 / 1000);
            String weather = w.isThundering() ? "Fırtına" : (w.hasStorm() ? "Yağmurlu" : "Açık");
            Material wm = w.isThundering() ? Material.LIGHTNING_ROD : (w.hasStorm() ? Material.WATER_BUCKET : Material.SUNFLOWER);
            Location l = p.getLocation();
            s.fill(Material.PURPLE_STAINED_GLASS_PANE);
            s.set(11, Util.icon("app_clock", Material.CLOCK, String.format("§l§b%02d:%02d", hour, min), "§7Oyun günü: " + (w.getFullTime() / 24000 + 1)), null);
            s.set(13, Util.item(wm, "§fHava: " + weather, "§7Boyut: " + dimName(w)), null);
            s.set(15, Util.icon("pin", Material.COMPASS, "§fKonum", "§7" + l.getBlockX() + ", " + l.getBlockY() + ", " + l.getBlockZ()), null);
            backBtn(s, 22, Phone::home);
        });
    }

    // ------------------------------------------------------------------
    // NOTLAR
    // ------------------------------------------------------------------
    private static final String[] PRESETS = {"Ev", "Base", "Maden", "Portal", "Köy", "Tarla", "Diğer"};

    private static String locText(Player p) {
        Location l = p.getLocation();
        return "Konum: " + l.getBlockX() + ", " + l.getBlockY() + ", " + l.getBlockZ()
                + "\nBoyut: " + dimName(p.getWorld())
                + "\nOyun günü: " + (p.getWorld().getFullTime() / 24000 + 1);
    }

    public static void notes(Player p) {
        List<Store.Note> list = st().notes(p.getUniqueId());
        Screen s = new Screen("§l§eNot Defteri §r§8(" + list.size() + "/20)", 6);
        s.fill(Material.YELLOW_STAINED_GLASS_PANE);
        s.set(0, Util.icon("plus", Material.WRITABLE_BOOK, "§a+ Yazılı Not", "§7Başlık ve metni sohbete yazarsın"), Phone::newNote);
        s.set(1, Util.icon("pin", Material.COMPASS, "§a+ Konumumu Kaydet", "§7Koordinatın otomatik yazılır"), Phone::newLocationNote);
        for (int i = 0; i < list.size() && i < 20; i++) {
            final Store.Note n = list.get(i);
            List<String> lines = Util.wrap(n.body, 32, "§7");
            if (lines.size() > 4) lines = lines.subList(0, 4);
            s.set(9 + i, Util.item(Material.BOOK, "§e" + n.title, lines.toArray(new String[0])), pp -> noteView(pp, n));
        }
        backBtn(s, 49, Phone::home);
        s.open(p);
    }

    private static void newNote(Player p) {
        List<Store.Note> list = st().notes(p.getUniqueId());
        if (list.size() >= 20) {
            msg(p, "§cEn fazla 20 not tutabilirsin. Birini sil.");
            notes(p);
            return;
        }
        ask(p, "Not başlığını sohbete yaz.", (p2, title) ->
                ask(p2, "Şimdi not metnini sohbete yaz.", (p3, body) -> {
                    String t = trim(title, 40);
                    st().notes(p3.getUniqueId()).add(new Store.Note(t.isEmpty() ? "Adsız" : t, trim(body, 500)));
                    st().dirty = true;
                    msg(p3, "§aNot eklendi.");
                    notes(p3);
                }, Phone::notes), Phone::notes);
    }

    private static void newLocationNote(Player p) {
        List<Store.Note> list = st().notes(p.getUniqueId());
        if (list.size() >= 20) {
            msg(p, "§cEn fazla 20 not tutabilirsin. Birini sil.");
            notes(p);
            return;
        }
        Screen s = new Screen("§l§eKonum adı", 3);
        s.fill(Material.YELLOW_STAINED_GLASS_PANE);
        int[] pos = {10, 11, 12, 13, 14, 15, 16};
        for (int i = 0; i < PRESETS.length; i++) {
            final String name = PRESETS[i].equals("Diğer") ? "Konum" : PRESETS[i];
            s.set(pos[i], Util.item(Material.PAPER, "§e" + PRESETS[i]), pp -> {
                st().notes(pp.getUniqueId()).add(new Store.Note(name, locText(pp)));
                st().dirty = true;
                msg(pp, "§aKonum kaydedildi.");
                notes(pp);
            });
        }
        backBtn(s, 22, Phone::notes);
        s.open(p);
    }

    private static void noteView(Player p, Store.Note n) {
        Screen s = new Screen("§l§e" + trim(n.title, 20), 3);
        s.fill(Material.YELLOW_STAINED_GLASS_PANE);
        List<String> lines = Util.wrap(n.body, 32, "§7");
        s.set(4, Util.item(Material.BOOK, "§e" + n.title, lines.toArray(new String[0])), null);
        s.set(10, Util.item(Material.COMPASS, "§aKonumu Güncelle", "§7Notu bulunduğun konumla değiştirir"), pp -> {
            n.body = locText(pp);
            st().dirty = true;
            noteView(pp, n);
        });
        s.set(12, Util.icon("edit", Material.WRITABLE_BOOK, "§bDüzenle", "§7Başlık ve metni değiştir"), pp ->
                ask(pp, "Yeni başlığı yaz. Değişmesin istiyorsan §c-§f yaz.", (p2, t) ->
                        ask(p2, "Yeni metni yaz. Değişmesin istiyorsan §c-§f yaz.", (p3, b) -> {
                            if (!t.equals("-") && !t.isEmpty()) n.title = trim(t, 40);
                            if (!b.equals("-") && !b.isEmpty()) n.body = trim(b, 500);
                            st().dirty = true;
                            notes(p3);
                        }, Phone::notes), Phone::notes));
        s.set(14, Util.icon("trash", Material.BARRIER, "§cSil"), pp -> {
            st().notes(pp.getUniqueId()).remove(n);
            st().dirty = true;
            notes(pp);
        });
        backBtn(s, 16, Phone::notes);
        s.open(p);
    }

    // ------------------------------------------------------------------
    // ILANLAR
    // ------------------------------------------------------------------
    private static long minsLeft(Store.Listing l) {
        return Math.max(1, (long) Math.ceil((l.expires - System.currentTimeMillis()) / 60000.0));
    }

    private static List<Store.Listing> mine(UUID id) {
        List<Store.Listing> r = new ArrayList<>();
        for (Store.Listing l : st().listings) if (l.owner.equals(id)) r.add(l);
        return r;
    }

    public static void listingsMenu(Player viewer) {
        live(viewer, "§l§cİlanlar", 3, (s, p) -> {
            int count = mine(p.getUniqueId()).size();
            s.fill(Material.RED_STAINED_GLASS_PANE);
            s.set(4, Util.icon("app_list", Material.NAME_TAG, "§7Aktif ilanların: §f" + count + "/" + MAX_LISTINGS,
                    "§8Her ilan " + LISTING_MIN + " dk yayında kalır.", "§8Süre dolunca ya da oyundan çıkınca", "§8eşya envanterine geri döner."), null);
            s.set(11, Util.icon("plus", Material.EMERALD, "§aİlan Ver", "§7Çantandan bir eşya sat"), Phone::createListing);
            s.set(13, Util.icon("inbox", Material.CHEST, "§eTüm İlanlar", "§7Başkalarının ilanlarına bak"), Phone::browseListings);
            s.set(15, Util.icon("app_notes", Material.BOOK, "§bİlanlarım (" + count + ")", "§7İptal etmek için tıkla"), Phone::myListings);
            backBtn(s, 22, Phone::home);
        });
    }

    private static boolean listable(ItemStack it) {
        return it != null && it.getType() != Material.AIR && !TelefonPlugin.I.isPhone(it);
    }

    private static void createListing(Player p) {
        if (mine(p.getUniqueId()).size() >= MAX_LISTINGS) {
            msg(p, "§cEn fazla " + MAX_LISTINGS + " ilanın olabilir. Birini iptal et ya da süresinin dolmasını bekle.");
            listingsMenu(p);
            return;
        }
        if (st().listings.size() >= MAX_TOTAL_LISTINGS) {
            msg(p, "§cSunucuda şu an çok fazla ilan var, sonra dene.");
            listingsMenu(p);
            return;
        }
        PlayerInventory inv = p.getInventory();
        Screen s = new Screen("§l§cEşya seç", 6);
        s.fill(Material.GRAY_STAINED_GLASS_PANE);
        boolean any = false;
        for (int slot = 0; slot < 36; slot++) {
            ItemStack it = inv.getItem(slot);
            if (!listable(it)) continue;
            any = true;
            final int invSlot = slot;
            int screenSlot = slot >= 9 ? slot - 9 : 27 + slot;
            s.set(screenSlot, Util.withLore(it, "§8────────", "§aİlana koymak için tıkla"), pp -> chooseAmount(pp, invSlot));
        }
        if (!any) s.set(22, Util.item(Material.BARRIER, "§cİlana koyabileceğin eşya yok"), null);
        backBtn(s, 49, Phone::listingsMenu);
        s.open(p);
    }

    private static void chooseAmount(Player p, int invSlot) {
        ItemStack it = p.getInventory().getItem(invSlot);
        if (!listable(it)) {
            msg(p, "§cEşya yerinde değil.");
            createListing(p);
            return;
        }
        final ItemStack orig = it.clone();
        int total = it.getAmount();
        if (total == 1) {
            askPrice(p, invSlot, orig, 1);
            return;
        }
        Screen s = new Screen("§l§cKaç adet?", 3);
        s.fill(Material.GRAY_STAINED_GLASS_PANE);
        int half = total / 2;
        s.set(11, Util.withLore(orig, "§aHepsi (" + total + ")"), pp -> askPrice(pp, invSlot, orig, total));
        if (half >= 2) s.set(13, Util.withLore(orig, "§eYarısı (" + half + ")"), pp -> askPrice(pp, invSlot, orig, half));
        s.set(15, Util.withLore(orig, "§b1 adet"), pp -> askPrice(pp, invSlot, orig, 1));
        backBtn(s, 22, Phone::createListing);
        s.open(p);
    }

    private static void askPrice(Player p, int invSlot, ItemStack orig, int amount) {
        keypad(p, "İlan Fiyatı", Util.itemName(orig) + " x" + amount + " için", CUR, 100_000_000L, (pp, price) -> {
            if (mine(pp.getUniqueId()).size() >= MAX_LISTINGS) {
                msg(pp, "§cEn fazla " + MAX_LISTINGS + " ilanın olabilir.");
                listingsMenu(pp);
                return;
            }
            PlayerInventory inv = pp.getInventory();
            ItemStack cur = inv.getItem(invSlot);
            if (cur == null || !cur.isSimilar(orig) || cur.getAmount() < amount) {
                msg(pp, "§cEşya yerinde değil, tekrar dene.");
                createListing(pp);
                return;
            }
            ItemStack listed = cur.clone();
            listed.setAmount(amount);
            if (cur.getAmount() == amount) inv.setItem(invSlot, null);
            else cur.setAmount(cur.getAmount() - amount);

            Store.Listing l = new Store.Listing();
            long now = System.currentTimeMillis();
            l.id = now + "-" + (int) (Math.random() * 1000);
            l.owner = pp.getUniqueId();
            l.ownerName = pp.getName();
            l.item = listed;
            l.price = price;
            l.created = now;
            l.expires = now + LISTING_MIN * 60000L;
            st().listings.add(l);
            st().dirty = true;
            pp.playSound(pp.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1f);
            msg(pp, "§aİlan yayınlandı: " + Util.itemName(listed) + " x" + amount + " §7- §a" + Util.fmt(price) + " " + CUR
                    + " §7(" + LISTING_MIN + " dk)");
            listingsMenu(pp);
        }, Phone::createListing);
    }

    private static void browseListings(Player viewer) {
        live(viewer, "§l§cTüm İlanlar", 6, (s, p) -> {
            long now = System.currentTimeMillis();
            List<Store.Listing> list = new ArrayList<>();
            for (Store.Listing l : st().listings) {
                if (!l.owner.equals(p.getUniqueId()) && l.expires > now) list.add(l);
            }
            list.sort((a, b) -> Long.compare(b.created, a.created));
            s.fill(Material.GRAY_STAINED_GLASS_PANE);
            for (int i = 0; i < list.size() && i < 45; i++) {
                final Store.Listing l = list.get(i);
                s.set(i, Util.withLore(l.item, "§8────────", "§2Fiyat: " + Util.fmt(l.price) + " " + CUR,
                        "§8Satıcı: " + l.ownerName, "§8Kalan: " + minsLeft(l) + " dk", "§eSatın almak için tıkla"),
                        pp -> confirmBuy(pp, l));
            }
            if (list.isEmpty()) s.set(22, Util.item(Material.BARRIER, "§7Şu an başka oyuncuların ilanı yok"), null);
            backBtn(s, 49, Phone::listingsMenu);
        });
    }

    private static void confirmBuy(Player p, Store.Listing l) {
        Screen s = new Screen("§l§cSatın al?", 3);
        s.fill(Material.GRAY_STAINED_GLASS_PANE);
        s.set(4, Util.withLore(l.item, "§8────────", "§2Fiyat: " + Util.fmt(l.price) + " " + CUR, "§8Satıcı: " + l.ownerName), null);
        s.set(11, Util.item(Material.LIME_CONCRETE, "§a§lSatın Al", "§7Bakiyen: §a" + Util.fmt(st().getMoney(p.getUniqueId())) + " " + CUR),
                pp -> purchase(pp, l.id));
        s.set(15, Util.item(Material.RED_CONCRETE, "§c§lVazgeç"), Phone::browseListings);
        s.open(p);
    }

    private static void purchase(Player p, String listingId) {
        Store.Listing found = null;
        for (Store.Listing l : st().listings) if (l.id.equals(listingId)) found = l;
        if (found == null || found.expires <= System.currentTimeMillis()) {
            msg(p, "§cBu ilan artık yok (satıldı ya da süresi doldu).");
            browseListings(p);
            return;
        }
        if (found.owner.equals(p.getUniqueId())) {
            msg(p, "§cKendi ilanını alamazsın.");
            browseListings(p);
            return;
        }
        if (st().getMoney(p.getUniqueId()) < found.price) {
            msg(p, "§cYetersiz bakiye. Gereken: " + Util.fmt(found.price) + " " + CUR);
            browseListings(p);
            return;
        }
        st().listings.remove(found);
        st().addMoney(p.getUniqueId(), -found.price);
        st().addMoney(found.owner, found.price);
        giveItem(p, found.item);
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
        deliver(found.owner, "İlan", Util.itemName(found.item) + " x" + found.item.getAmount() + " satıldı: +"
                + Util.fmt(found.price) + " " + CUR + " (alıcı: " + p.getName() + ")");
        msg(p, "§aSatın aldın: " + Util.itemName(found.item) + " x" + found.item.getAmount() + " §7(-" + Util.fmt(found.price) + " " + CUR + ")");
        browseListings(p);
    }

    private static void myListings(Player viewer) {
        live(viewer, "§l§bİlanlarım", 3, (s, p) -> {
            List<Store.Listing> list = mine(p.getUniqueId());
            s.fill(Material.GRAY_STAINED_GLASS_PANE);
            for (int i = 0; i < list.size() && i < 5; i++) {
                final Store.Listing l = list.get(i);
                s.set(11 + i, Util.withLore(l.item, "§8────────", "§2Fiyat: " + Util.fmt(l.price) + " " + CUR,
                        "§8Kalan: " + minsLeft(l) + " dk", "§cİptal etmek için tıkla"), pp -> {
                    if (st().listings.remove(l)) {
                        st().dirty = true;
                        giveItem(pp, l.item);
                        msg(pp, "§aİlan iptal edildi, eşya envanterine geri döndü.");
                    }
                    myListings(pp);
                });
            }
            if (list.isEmpty()) s.set(13, Util.item(Material.BARRIER, "§7Aktif ilanın yok"), null);
            backBtn(s, 22, Phone::listingsMenu);
        });
    }

    // ------------------------------------------------------------------
    // AYARLAR
    // ------------------------------------------------------------------
    public static void settings(Player p) {
        Store.Settings se = st().settings(p.getUniqueId());
        Screen s = new Screen("§l§7Ayarlar", 3);
        s.fill(Material.GRAY_STAINED_GLASS_PANE);
        s.set(10, Util.item(se.notify ? Material.LIME_DYE : Material.GRAY_DYE,
                "§fBildirimler: " + (se.notify ? "§aAçık" : "§cKapalı"), "§7Mesaj gelince ses ve yazı"), pp -> {
            Store.Settings x = st().settings(pp.getUniqueId());
            x.notify = !x.notify;
            st().dirty = true;
            settings(pp);
        });
        s.set(12, Util.item(Material.NOTE_BLOCK, "§fZil sesi: §b" + RING_NAMES[Math.floorMod(se.ring, RING_NAMES.length)],
                "§7Değiştirmek için tıkla"), pp -> {
            Store.Settings x = st().settings(pp.getUniqueId());
            x.ring = (x.ring + 1) % RINGS.length;
            st().dirty = true;
            ring(pp);
            settings(pp);
        });
        s.set(14, Util.icon("bell", Material.BELL, "§fZili Çal", "§7Sesi dene"), pp -> ring(pp));
        s.set(16, Util.item(WALLS[Math.floorMod(se.wall, WALLS.length)], "§fDuvar kağıdı: §b" + WALL_NAMES[Math.floorMod(se.wall, WALL_NAMES.length)],
                "§7Değiştirmek için tıkla"), pp -> {
            Store.Settings x = st().settings(pp.getUniqueId());
            x.wall = (x.wall + 1) % WALLS.length;
            st().dirty = true;
            settings(pp);
        });
        backBtn(s, 22, Phone::home);
        s.open(p);
    }
}

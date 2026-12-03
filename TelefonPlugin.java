package com.telefon;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import io.papermc.paper.event.player.AsyncChatEvent;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public final class TelefonPlugin extends JavaPlugin implements Listener {
    public static TelefonPlugin I;
    public Store store;
    public boolean packMode = false;
    private String packUrl = "";
    private String packSha1 = "";
    private NamespacedKey phoneKey;

    private static final class Prompt {
        BiConsumer<Player, String> ok;
        Consumer<Player> cancel;
        BukkitTask timeout;
    }

    private final Map<UUID, Prompt> prompts = new HashMap<>();

    @Override
    public void onEnable() {
        I = this;
        saveDefaultConfig();
        packUrl = getConfig().getString("resource-pack-url", "").trim();
        packSha1 = getConfig().getString("resource-pack-sha1", "").trim();
        packMode = !packUrl.isEmpty();
        if (!packMode) getLogger().warning("config.yml icinde resource-pack-url bos: sandik gorunumu kullaniliyor.");
        getDataFolder().mkdirs();
        store = new Store(new File(getDataFolder(), "data.yml"));
        store.load();
        phoneKey = new NamespacedKey(this, "telefon");

        Bukkit.getPluginManager().registerEvents(this, this);
        registerRecipe();

        // Canli ekran: her saniye
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                Inventory top = p.getOpenInventory().getTopInventory();
                if (top.getHolder() instanceof Screen s && s.live != null) s.live.accept(p);
            }
        }, 20L, 20L);

        // Ilan suresi kontrolu: her saniye
        Bukkit.getScheduler().runTaskTimer(this, this::expireListings, 20L, 20L);

        // Kaydetme: 5 dakikada bir
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            if (store.dirty) store.save();
        }, 6000L, 6000L);

        getLogger().info("Telefon eklentisi aktif.");
    }

    @Override
    public void onDisable() {
        // Acik ilanlari sahiplerine geri ver
        for (Store.Listing l : new ArrayList<>(store.listings)) returnListing(l);
        store.save();
    }

    // ------------------------------------------------------------------
    // Telefon esyasi
    // ------------------------------------------------------------------
    public ItemStack phoneItem() {
        ItemStack it = Util.item(Material.ECHO_SHARD, "§b§lTelefon", "§7Sağ tıkla ve kullan");
        ItemMeta m = it.getItemMeta();
        m.getPersistentDataContainer().set(phoneKey, PersistentDataType.BYTE, (byte) 1);
        it.setItemMeta(m);
        return it;
    }

    public boolean isPhone(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return false;
        return it.getItemMeta().getPersistentDataContainer().has(phoneKey, PersistentDataType.BYTE);
    }

    private void registerRecipe() {
        ShapedRecipe r = new ShapedRecipe(new NamespacedKey(this, "telefon_tarif"), phoneItem());
        r.shape("III", "IGI", "IRI");
        r.setIngredient('I', Material.IRON_INGOT);
        r.setIngredient('G', Material.GLASS_PANE);
        r.setIngredient('R', Material.REDSTONE);
        Bukkit.addRecipe(r);
    }

    // ------------------------------------------------------------------
    // Sohbetten yazi alma
    // ------------------------------------------------------------------
    public void registerPrompt(UUID id, BiConsumer<Player, String> ok, Consumer<Player> cancel) {
        Prompt old = prompts.remove(id);
        if (old != null && old.timeout != null) old.timeout.cancel();
        Prompt pr = new Prompt();
        pr.ok = ok;
        pr.cancel = cancel;
        pr.timeout = Bukkit.getScheduler().runTaskLater(this, () -> {
            Prompt cur = prompts.get(id);
            if (cur == pr) {
                prompts.remove(id);
                Player p = Bukkit.getPlayer(id);
                if (p != null) {
                    p.sendMessage(Util.c("§c[Telefon] Süre doldu."));
                    pr.cancel.accept(p);
                }
            }
        }, 20L * 60);
        prompts.put(id, pr);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent e) {
        Prompt pr = prompts.get(e.getPlayer().getUniqueId());
        if (pr == null) return;
        e.setCancelled(true);
        final String text = PlainTextComponentSerializer.plainText().serialize(e.message());
        final UUID id = e.getPlayer().getUniqueId();
        Bukkit.getScheduler().runTask(this, () -> {
            Prompt cur = prompts.get(id);
            if (cur != pr) return;
            prompts.remove(id);
            if (pr.timeout != null) pr.timeout.cancel();
            Player p = Bukkit.getPlayer(id);
            if (p == null) return;
            if (text.trim().equalsIgnoreCase("iptal")) {
                p.sendMessage(Util.c("§c[Telefon] İptal edildi."));
                pr.cancel.accept(p);
            } else {
                pr.ok.accept(p, text);
            }
        });
    }

    // ------------------------------------------------------------------
    // Menu tiklamalari
    // ------------------------------------------------------------------
    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Screen screen)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() == null || e.getClickedInventory() != e.getView().getTopInventory()) return;
        Consumer<Player> act = screen.action(e.getRawSlot());
        if (act != null) Bukkit.getScheduler().runTask(this, () -> act.accept(p));
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Screen) e.setCancelled(true);
    }

    // ------------------------------------------------------------------
    // Telefonu kullanma
    // ------------------------------------------------------------------
    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (!isPhone(e.getItem())) return;
        e.setCancelled(true);
        Phone.home(e.getPlayer());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        store.remember(p.getUniqueId(), p.getName());
        List<ItemStack> pend = store.pending.remove(p.getUniqueId());
        if (pend != null && !pend.isEmpty()) {
            for (ItemStack it : pend) Phone.giveItem(p, it);
            store.dirty = true;
            Bukkit.getScheduler().runTaskLater(this, () ->
                    p.sendMessage(Util.c("§b[Telefon] §fSüresi dolan ilan eşyaların envanterine geri döndü.")), 40L);
        }
        if (packMode) {
            Bukkit.getScheduler().runTaskLater(this, () -> p.setResourcePack(packUrl, packSha1.isEmpty() ? null : packSha1, getConfig().getBoolean("resource-pack-required", true)), 10L);
        }
        long unread = store.inbox(p.getUniqueId()).stream().filter(m -> !m.read).count();
        if (unread > 0) {
            Bukkit.getScheduler().runTaskLater(this, () ->
                    p.sendMessage(Util.c("§b[Telefon] §f" + unread + " okunmamış mesajın var.")), 40L);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        Prompt pr = prompts.remove(p.getUniqueId());
        if (pr != null && pr.timeout != null) pr.timeout.cancel();
        // Oyundan cikinca ilanlar envantere geri doner
        for (Store.Listing l : new ArrayList<>(store.listings)) {
            if (l.owner.equals(p.getUniqueId())) returnListing(l);
        }
        store.save();
    }

    // ------------------------------------------------------------------
    // Ilan suresi / iade
    // ------------------------------------------------------------------
    private void returnListing(Store.Listing l) {
        if (!store.listings.remove(l)) return;
        store.dirty = true;
        Player p = Bukkit.getPlayer(l.owner);
        if (p != null && p.isOnline()) {
            Phone.giveItem(p, l.item);
        } else {
            store.addPending(l.owner, l.item);
        }
    }

    private void expireListings() {
        long now = System.currentTimeMillis();
        for (Store.Listing l : new ArrayList<>(store.listings)) {
            if (l.expires <= now) {
                returnListing(l);
                Player p = Bukkit.getPlayer(l.owner);
                if (p != null) {
                    p.sendMessage(Util.c("§b[Telefon] §fİlanının süresi doldu, eşya envanterine geri döndü: §e"
                            + Util.itemName(l.item) + " x" + l.item.getAmount()));
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Komutlar
    // ------------------------------------------------------------------
    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length == 0) {
            if (sender instanceof Player p) Phone.home(p);
            else sender.sendMessage("Kullanım: /telefon ver|para|bakiye");
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "bakiye" -> {
                if (!(sender instanceof Player p)) {
                    sender.sendMessage("Sadece oyuncular.");
                    return true;
                }
                p.sendMessage(Util.c("§b[Telefon] §fBakiyen: §a" + Util.fmt(store.getMoney(p.getUniqueId())) + " " + Phone.CUR));
            }
            case "ver" -> {
                if (!sender.hasPermission("telefon.admin")) {
                    sender.sendMessage(Util.c("§cYetkin yok."));
                    return true;
                }
                Player target = args.length > 1 ? Bukkit.getPlayerExact(args[1]) : (sender instanceof Player pp ? pp : null);
                if (target == null) {
                    sender.sendMessage(Util.c("§cOyuncu bulunamadı."));
                    return true;
                }
                Phone.giveItem(target, phoneItem());
                sender.sendMessage(Util.c("§aTelefon verildi: " + target.getName()));
            }
            case "para" -> {
                if (!sender.hasPermission("telefon.admin")) {
                    sender.sendMessage(Util.c("§cYetkin yok."));
                    return true;
                }
                if (args.length < 3) {
                    sender.sendMessage(Util.c("§eKullanım: /telefon para <oyuncu> <miktar>"));
                    return true;
                }
                UUID id = store.findByName(args[1]);
                if (id == null) {
                    sender.sendMessage(Util.c("§cOyuncu bulunamadı (sunucuya hiç girmemiş olabilir)."));
                    return true;
                }
                long amt;
                try {
                    amt = Long.parseLong(args[2]);
                } catch (NumberFormatException ex) {
                    sender.sendMessage(Util.c("§cGeçersiz sayı."));
                    return true;
                }
                store.addMoney(id, amt);
                sender.sendMessage(Util.c("§a" + store.nameOf(id) + " yeni bakiye: " + Util.fmt(store.getMoney(id)) + " " + Phone.CUR));
            }
            default -> sender.sendMessage(Util.c("§eKullanım: /telefon [ver|para|bakiye]"));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String s : new String[]{"bakiye", "ver", "para"}) {
                if (s.startsWith(args[0].toLowerCase(Locale.ROOT))) out.add(s);
            }
        } else if (args.length == 2 && (args[0].equalsIgnoreCase("ver") || args[0].equalsIgnoreCase("para"))) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT))) out.add(p.getName());
            }
        }
        return out;
    }
}

package ru.adminmenu;

import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.*;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.*;

public class Main extends JavaPlugin implements Listener, CommandExecutor {
    static final String[] CMDS = {"adminmenu", "mute", "ban", "check", "unban", "god", "fly", "tp",
            "vanish", "prefix", "day", "night", "kick", "gm"};
    final Map<String, Long> mutes = new HashMap<>();
    final Map<String, String> muteReasons = new HashMap<>();
    final Set<UUID> god = new HashSet<>(), vanished = new HashSet<>();
    final Map<UUID, Long> lastSneak = new HashMap<>();
    Menu menu;
    File dataFile;

    @Override
    public void onEnable() {
        getDataFolder().mkdirs();
        dataFile = new File(getDataFolder(), "data.yml");
        YamlConfiguration y = YamlConfiguration.loadConfiguration(dataFile);
        if (y.getConfigurationSection("mutes") != null) {
            for (String k : y.getConfigurationSection("mutes").getKeys(false)) {
                mutes.put(k, y.getLong("mutes." + k + ".until"));
                muteReasons.put(k, y.getString("mutes." + k + ".reason", ""));
            }
        }
        menu = new Menu(this);
        Bukkit.getPluginManager().registerEvents(this, this);
        Bukkit.getPluginManager().registerEvents(menu, this);
        for (String c : CMDS) getCommand(c).setExecutor(this);
    }

    void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (String k : mutes.keySet()) {
            y.set("mutes." + k + ".until", mutes.get(k));
            y.set("mutes." + k + ".reason", muteReasons.get(k));
        }
        try { y.save(dataFile); } catch (Exception ex) { ex.printStackTrace(); }
    }

    /** ms; 0 = навсегда; -1 = ошибка */
    static long parse(String s) {
        s = s.toLowerCase().trim();
        if (s.equals("perm") || s.equals("0") || s.equals("навсегда") || s.equals("forever")) return 0;
        if (!s.matches("^\\d+[smhdwсмчдн]$")) return -1;
        long n = Long.parseLong(s.substring(0, s.length() - 1));
        if (n <= 0) return -1;
        switch (s.charAt(s.length() - 1)) {
            case 's': case 'с': return n * 1000L;
            case 'm': case 'м': return n * 60000L;
            case 'h': case 'ч': return n * 3600000L;
            case 'd': case 'д': return n * 86400000L;
            default: return n * 604800000L;
        }
    }

    static String fmt(long ms) {
        if (ms == 0) return "навсегда";
        long s = ms / 1000;
        if (s % 604800 == 0) return (s / 604800) + " нед.";
        if (s % 86400 == 0) return (s / 86400) + " дн.";
        if (s % 3600 == 0) return (s / 3600) + " ч.";
        if (s % 60 == 0) return (s / 60) + " мин.";
        return s + " сек.";
    }

    static String rest(String[] a, int from, String def) {
        return a.length > from ? String.join(" ", Arrays.copyOfRange(a, from, a.length)) : def;
    }

    void usage(CommandSender s, String u) { s.sendMessage("§cИспользование: " + u); }

    Player online(CommandSender s, String name) {
        Player p = Bukkit.getPlayerExact(name);
        if (p == null) s.sendMessage("§cИгрок " + name + " не в сети.");
        return p;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] a) {
        if (!sender.hasPermission("adminmenu.admin")) { sender.sendMessage("§cНет прав."); return true; }
        switch (cmd.getName().toLowerCase()) {
            case "adminmenu": {
                if (sender instanceof Player p) menu.open(p);
                return true;
            }
            case "ban": {
                if (a.length < 2) { usage(sender, "/ban ник время причина"); return true; }
                long d = parse(a[1]);
                if (d < 0) { sender.sendMessage("§cВремя: 10m, 2h, 3d, 1w или perm"); return true; }
                String reason = rest(a, 2, "Не указана");
                Date exp = d == 0 ? null : new Date(System.currentTimeMillis() + d);
                Bukkit.getBanList(BanList.Type.NAME).addBan(a[0], reason, exp, sender.getName());
                Player t = Bukkit.getPlayerExact(a[0]);
                if (t != null) t.kickPlayer("§cВы забанены\n§7Причина: §f" + reason + "\n§7Срок: §f" + fmt(d));
                Bukkit.broadcastMessage("§c" + a[0] + " забанен (" + fmt(d) + "). Причина: " + reason);
                return true;
            }
            case "unban": {
                if (a.length < 1) { usage(sender, "/unban ник"); return true; }
                Bukkit.getBanList(BanList.Type.NAME).pardon(a[0]);
                sender.sendMessage("§a" + a[0] + " разбанен.");
                return true;
            }
            case "mute": {
                if (a.length < 2) { usage(sender, "/mute ник время причина"); return true; }
                long d = parse(a[1]);
                if (d < 0) { sender.sendMessage("§cВремя: 10m, 2h, 3d, 1w или perm"); return true; }
                String reason = rest(a, 2, "Не указана");
                String k = a[0].toLowerCase();
                mutes.put(k, d == 0 ? -1L : System.currentTimeMillis() + d);
                muteReasons.put(k, reason);
                save();
                Player t = Bukkit.getPlayerExact(a[0]);
                if (t != null) t.sendMessage("§cВас замутили на " + fmt(d) + ". Причина: " + reason);
                sender.sendMessage("§a" + a[0] + " замучен на " + fmt(d) + ".");
                return true;
            }
            case "check": {
                if (a.length < 1) { usage(sender, "/check ник"); return true; }
                String k = a[0].toLowerCase();
                boolean banned = Bukkit.getBanList(BanList.Type.NAME).isBanned(a[0]);
                Long u = mutes.get(k);
                boolean muted = u != null && (u == -1 || u > System.currentTimeMillis());
                sender.sendMessage("§e--- Check " + a[0] + " ---");
                sender.sendMessage("§7Бан: " + (banned ? "§cда" : "§aнет") + " §7| Мут: " + (muted ? "§cда (" + muteReasons.get(k) + ")" : "§aнет"));
                Player t = Bukkit.getPlayerExact(a[0]);
                if (t == null) sender.sendMessage("§7Оффлайн");
                else {
                    sender.sendMessage("§7Режим: §f" + t.getGameMode() + " §7| HP: §f" + (int) t.getHealth() + " §7| Пинг: §f" + t.getPing());
                    sender.sendMessage("§7IP: §f" + t.getAddress().getAddress().getHostAddress());
                    Location l = t.getLocation();
                    sender.sendMessage("§7Мир: §f" + l.getWorld().getName() + " §7XYZ: §f" + l.getBlockX() + " " + l.getBlockY() + " " + l.getBlockZ());
                }
                return true;
            }
            case "god": {
                Player t = a.length > 0 ? online(sender, a[0]) : (sender instanceof Player p ? p : null);
                if (t == null) return true;
                if (!god.remove(t.getUniqueId())) god.add(t.getUniqueId());
                sender.sendMessage("§7God для " + t.getName() + ": " + (god.contains(t.getUniqueId()) ? "§aвкл" : "§cвыкл"));
                return true;
            }
            case "fly": {
                Player t = a.length > 0 ? online(sender, a[0]) : (sender instanceof Player p ? p : null);
                if (t == null) return true;
                t.setAllowFlight(!t.getAllowFlight());
                sender.sendMessage("§7Fly для " + t.getName() + ": " + (t.getAllowFlight() ? "§aвкл" : "§cвыкл"));
                return true;
            }
            case "vanish": {
                Player t = a.length > 0 ? online(sender, a[0]) : (sender instanceof Player p ? p : null);
                if (t == null) return true;
                boolean on = !vanished.contains(t.getUniqueId());
                if (on) vanished.add(t.getUniqueId()); else vanished.remove(t.getUniqueId());
                for (Player o : Bukkit.getOnlinePlayers()) {
                    if (o.equals(t) || o.hasPermission("adminmenu.admin")) continue;
                    if (on) o.hidePlayer(this, t); else o.showPlayer(this, t);
                }
                sender.sendMessage("§7Vanish для " + t.getName() + ": " + (on ? "§aвкл" : "§cвыкл"));
                return true;
            }
            case "tp": {
                if (a.length < 1) { usage(sender, "/tp ник [ник2]"); return true; }
                if (a.length == 1) {
                    if (!(sender instanceof Player p)) return true;
                    Player t = online(sender, a[0]);
                    if (t != null) p.teleport(t);
                } else {
                    Player x = online(sender, a[0]), y = online(sender, a[1]);
                    if (x != null && y != null) x.teleport(y);
                }
                return true;
            }
            case "prefix": {
                if (a.length < 2) { usage(sender, "/prefix ник префикс"); return true; }
                String pr = rest(a, 1, "").replace('&', '§');
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                        "lp user " + a[0] + " meta setprefix 100 \"" + rest(a, 1, "") + "\"");
                sender.sendMessage("§aПрефикс для " + a[0] + " установлен: " + pr);
                return true;
            }
            case "day": case "night": {
                if (!(sender instanceof Player p)) return true;
                p.getWorld().setTime(cmd.getName().equalsIgnoreCase("day") ? 1000 : 13000);
                sender.sendMessage("§aВремя изменено.");
                return true;
            }
            case "kick": {
                if (a.length < 1) { usage(sender, "/kick ник причина"); return true; }
                Player t = online(sender, a[0]);
                if (t != null) t.kickPlayer("§cВас кикнули\n§7Причина: §f" + rest(a, 1, "Не указана"));
                return true;
            }
            case "gm": {
                if (a.length < 1) { usage(sender, "/gm 0|1|2|3 [ник]"); return true; }
                GameMode gm;
                switch (a[0].toLowerCase()) {
                    case "0": case "s": case "survival": gm = GameMode.SURVIVAL; break;
                    case "1": case "c": case "creative": gm = GameMode.CREATIVE; break;
                    case "2": case "a": case "adventure": gm = GameMode.ADVENTURE; break;
                    case "3": case "sp": case "spectator": gm = GameMode.SPECTATOR; break;
                    default: usage(sender, "/gm 0|1|2|3 [ник]"); return true;
                }
                Player t = a.length > 1 ? online(sender, a[1]) : (sender instanceof Player p ? p : null);
                if (t != null) { t.setGameMode(gm); sender.sendMessage("§aРежим " + gm + " для " + t.getName()); }
                return true;
            }
        }
        return true;
    }

    // Двойное нажатие Shift (sneak) открывает меню
    @EventHandler
    public void onSneak(PlayerToggleSneakEvent e) {
        Player p = e.getPlayer();
        if (!e.isSneaking() || !p.hasPermission("adminmenu.admin")) return;
        long now = System.currentTimeMillis();
        Long last = lastSneak.put(p.getUniqueId(), now);
        if (last != null && now - last < 350) {
            lastSneak.remove(p.getUniqueId());
            Bukkit.getScheduler().runTask(this, () -> menu.open(p));
        }
    }

    @EventHandler
    public void onDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && god.contains(p.getUniqueId())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onChat(org.bukkit.event.player.AsyncPlayerChatEvent e) {
        String k = e.getPlayer().getName().toLowerCase();
        Long u = mutes.get(k);
        if (u == null) return;
        if (u != -1 && u < System.currentTimeMillis()) { mutes.remove(k); muteReasons.remove(k); save(); return; }
        e.setCancelled(true);
        e.getPlayer().sendMessage("§cВы в муте. Причина: " + muteReasons.get(k));
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        if (e.getPlayer().hasPermission("adminmenu.admin")) return;
        for (UUID id : vanished) {
            Player v = Bukkit.getPlayer(id);
            if (v != null) e.getPlayer().hidePlayer(this, v);
        }
    }
                  }

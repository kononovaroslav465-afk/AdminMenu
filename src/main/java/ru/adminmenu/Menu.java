package ru.adminmenu;

import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.*;

public class Menu implements Listener {
    final Main pl;

    static class Holder implements InventoryHolder {
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    static class S {
        String sec = "players", open = null, target = null, time = "1d", reason = "Не указана", rank = null;
        int pp = 0, rp = 0;
    }

    final Map<UUID, S> sess = new HashMap<>();
    final Map<UUID, String> input = new HashMap<>();

    static final String[] RANKS = {"dragon", "d-helper", "bunny", "rabbit", "owner", "d.owner", "d.admin", "moon",
            "sponsor", "admin", "union", "barni", "water", "king", "shock", "dodev", "neiro", "sahur", "pegas",
            "god", "vampire", "glmoder", "stmoder", "dmoder", "moder+", "mlmoder", "helper", "youtube", "media",
            "cobra", "dracula", "hydra", "tiger", "bull"};
    static final String[] TIMES = {"1h", "1d", "7d", "30d", "perm"};
    static final int[] HEADS_PL = {20, 21, 22, 23, 24, 25, 26, 29, 30, 31, 32, 33, 34, 35};
    static final int[] HEADS_DON = {2, 3, 4, 5, 6, 7, 8, 11, 12, 13, 14, 15, 16, 17};
    static final int[] RANK_SLOTS = {20, 21, 22, 23, 24, 25, 26, 29, 30, 31, 32, 33, 34, 35, 38, 39, 40, 41, 42, 43, 44};
    static final int[] CMD_SLOTS = {11, 12, 13, 14, 15, 16, 17, 20, 21, 22, 23, 24, 25};
    static final String[][] CMDINFO = {
            {"Mute", "/mute ник время причина", "0"}, {"Ban", "/ban ник время причина", "0"},
            {"Check", "/check ник", "0"}, {"Unban", "/unban ник", "0"},
            {"God", "/god [ник]", "1"}, {"Fly", "/fly [ник]", "1"},
            {"Tp", "/tp ник [ник2]", "0"}, {"Vanish", "/vanish [ник]", "1"},
            {"Prefix", "/prefix ник префикс", "0"}, {"Day", "/day", "1"},
            {"Night", "/night", "1"}, {"Kick", "/kick ник причина", "0"},
            {"Gm", "/gm 0|1|2|3 [ник]", "0"}};

    public Menu(Main pl) { this.pl = pl; }

    static ItemStack it(Material m, String name, String... lore) {
        ItemStack i = new ItemStack(m);
        ItemMeta im = i.getItemMeta();
        im.setDisplayName(name);
        if (lore.length > 0) im.setLore(Arrays.asList(lore));
        i.setItemMeta(im);
        return i;
    }

    List<String> players() {
        List<String> l = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) l.add(p.getName());
        Collections.sort(l, String.CASE_INSENSITIVE_ORDER);
        return l;
    }

    int idx(int[] arr, int slot) {
        for (int i = 0; i < arr.length; i++) if (arr[i] == slot) return i;
        return -1;
    }

    void renderHeads(Inventory inv, S s, int[] slots) {
        List<String> pls = players();
        int start = s.pp * slots.length;
        for (int i = 0; i < slots.length; i++) {
            int n = start + i;
            if (n >= pls.size()) break;
            String name = pls.get(n);
            ItemStack h = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta m = (SkullMeta) h.getItemMeta();
            m.setOwningPlayer(Bukkit.getOfflinePlayer(name));
            m.setDisplayName((name.equals(s.target) ? "§a§l✔ " : "§f") + name);
            m.setLore(Arrays.asList("§7Нажми, чтобы выбрать"));
            h.setItemMeta(m);
            inv.setItem(slots[i], h);
        }
    }

    public void open(Player p) {
        S s = sess.computeIfAbsent(p.getUniqueId(), k -> new S());
        Holder h = new Holder();
        Inventory inv = Bukkit.createInventory(h, 54, "§c§lAdminMenu");
        h.inv = inv;
        ItemStack gray = it(Material.GRAY_STAINED_GLASS_PANE, " ");
        ItemStack black = it(Material.BLACK_STAINED_GLASS_PANE, " ");
        for (int r = 0; r < 6; r++) {
            inv.setItem(r * 9 + 1, gray);
            if (r >= 3) inv.setItem(r * 9, black);
        }
        inv.setItem(0, tab("players", s, "Игроки"));
        inv.setItem(9, tab("donate", s, "Донат"));
        inv.setItem(18, tab("cmds", s, "Команды сервера"));

        switch (s.sec) {
            case "players": renderPlayers(inv, s); break;
            case "donate": renderDonate(inv, s); break;
            default: renderCmds(inv); break;
        }
        p.openInventory(inv);
    }

    ItemStack tab(String id, S s, String name) {
        boolean on = s.sec.equals(id);
        return it(on ? Material.ORANGE_CONCRETE : Material.GRAY_CONCRETE, (on ? "§6§l" : "§7") + name);
    }

    void renderPlayers(Inventory inv, S s) {
        boolean ban = "ban".equals(s.open), mute = "mute".equals(s.open);
        inv.setItem(2, it(Material.RED_CONCRETE, "§cBan", "§7Нажми ▶ чтобы раскрыть"));
        inv.setItem(3, it(Material.ARROW, ban ? "§e▼" : "§e▶"));
        inv.setItem(5, it(Material.ORANGE_CONCRETE, "§6Mute", "§7Нажми ▶ чтобы раскрыть"));
        inv.setItem(6, it(Material.ARROW, mute ? "§e▼" : "§e▶"));
        if (!ban && !mute) return;
        inv.setItem(11, it(Material.PAPER, ban ? "§fБанить кого?" : "§fМутить кого?",
                "§7Выбрано: §e" + (s.target == null ? "никто" : s.target)));
        renderHeads(inv, s, HEADS_PL);
        inv.setItem(38, it(Material.CLOCK, ban ? "§fНа какое время?" : "§fМутить на сколько?", "§7Сейчас: §e" + s.time));
        for (int i = 0; i < TIMES.length; i++) {
            inv.setItem(39 + i, it(Material.LIME_DYE, (TIMES[i].equals(s.time) ? "§a§l" : "§a") + TIMES[i]));
        }
        inv.setItem(44, it(Material.WRITABLE_BOOK, "§eСвоё время", "§7Нажми и впиши в чат", "§7(10m, 2h, 3d, 1w, perm)"));
        inv.setItem(45, it(Material.ARROW, "§7◀ Игроки"));
        inv.setItem(46, it(Material.ARROW, "§7Игроки ▶"));
        inv.setItem(47, it(Material.BOOK, "§fПричина:", "§e" + s.reason, "§7Нажми, чтобы написать свою"));
        inv.setItem(49, it(Material.LIME_CONCRETE, ban ? "§a§lЗабанить" : "§a§lЗамутить"));
    }

    void renderDonate(Inventory inv, S s) {
        renderHeads(inv, s, HEADS_DON);
        int start = s.rp * RANK_SLOTS.length;
        for (int i = 0; i < RANK_SLOTS.length; i++) {
            int n = start + i;
            if (n >= RANKS.length) break;
            inv.setItem(RANK_SLOTS[i], it(Material.NAME_TAG, (RANKS[n].equals(s.rank) ? "§6§l✔ " : "§e") + RANKS[n]));
        }
        inv.setItem(45, it(Material.ARROW, "§7◀ Игроки"));
        inv.setItem(46, it(Material.ARROW, "§7Игроки ▶"));
        inv.setItem(47, it(Material.PAPER, "§fКому выдать донат?", "§7Игрок: §e" + (s.target == null ? "никто" : s.target),
                "§7Донат: §e" + (s.rank == null ? "не выбран" : s.rank)));
        inv.setItem(49, it(Material.LIME_CONCRETE, "§a§lВыдать донат"));
        inv.setItem(51, it(Material.ARROW, "§7◀ Донаты"));
        inv.setItem(52, it(Material.ARROW, "§7Донаты ▶"));
    }

    void renderCmds(Inventory inv) {
        inv.setItem(4, it(Material.BOOK, "§fКоманды для админов", "§7Зелёные — выполняются сразу,", "§7остальные подставятся в чат"));
        for (int i = 0; i < CMDINFO.length; i++) {
            boolean direct = CMDINFO[i][2].equals("1");
            inv.setItem(CMD_SLOTS[i], it(direct ? Material.LIME_CONCRETE : Material.YELLOW_CONCRETE,
                    "§f" + CMDINFO[i][0], "§7" + CMDINFO[i][1]));
        }
    }

    void ask(Player p, String what, String text) {
        input.put(p.getUniqueId(), what);
        p.closeInventory();
        p.sendMessage("§e" + text + " §7(или напиши «отмена»)");
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Holder)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() == null || !(e.getClickedInventory().getHolder() instanceof Holder)) return;
        int slot = e.getSlot();
        S s = sess.computeIfAbsent(p.getUniqueId(), k -> new S());

        if (slot == 0) { s.sec = "players"; open(p); return; }
        if (slot == 9) { s.sec = "donate"; open(p); return; }
        if (slot == 18) { s.sec = "cmds"; open(p); return; }

        switch (s.sec) {
            case "players": clickPlayers(p, s, slot); break;
            case "donate": clickDonate(p, s, slot); break;
            default: clickCmds(p, slot); break;
        }
    }

    void pick(S s, int[] slots, int slot) {
        int i = idx(slots, slot);
        if (i < 0) return;
        List<String> l = players();
        int n = s.pp * slots.length + i;
        if (n < l.size()) s.target = l.get(n);
    }

    void clickPlayers(Player p, S s, int slot) {
        if (slot == 2 || slot == 3) { s.open = "ban".equals(s.open) ? null : "ban"; s.pp = 0; open(p); return; }
        if (slot == 5 || slot == 6) { s.open = "mute".equals(s.open) ? null : "mute"; s.pp = 0; open(p); return; }
        if (s.open == null) return;
        pick(s, HEADS_PL, slot);
        if (slot >= 39 && slot <= 43) s.time = TIMES[slot - 39];
        if (slot == 44) { ask(p, "time", "Впиши время: 10m, 2h, 3d, 1w или perm"); return; }
        if (slot == 47) { ask(p, "reason", "Впиши причину"); return; }
        if (slot == 45 && s.pp > 0) s.pp--;
        if (slot == 46 && (s.pp + 1) * HEADS_PL.length < players().size()) s.pp++;
        if (slot == 49) {
            if (s.target == null) { p.sendMessage("§cСначала выбери игрока."); return; }
            String cmd = s.open + " " + s.target + " " + s.time + " " + s.reason;
            p.closeInventory();
            p.performCommand(cmd);
            s.target = null; s.reason = "Не указана"; s.open = null;
            return;
        }
        open(p);
    }

    void clickDonate(Player p, S s, int slot) {
        pick(s, HEADS_DON, slot);
        int r = idx(RANK_SLOTS, slot);
        if (r >= 0) {
            int n = s.rp * RANK_SLOTS.length + r;
            if (n < RANKS.length) s.rank = RANKS[n];
        }
        if (slot == 45 && s.pp > 0) s.pp--;
        if (slot == 46 && (s.pp + 1) * HEADS_DON.length < players().size()) s.pp++;
        if (slot == 51 && s.rp > 0) s.rp--;
        if (slot == 52 && (s.rp + 1) * RANK_SLOTS.length < RANKS.length) s.rp++;
        if (slot == 49) {
            if (s.target == null || s.rank == null) { p.sendMessage("§cВыбери игрока и донат."); return; }
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "lp user " + s.target + " parent set " + s.rank);
            p.sendMessage("§aИгроку §e" + s.target + " §aвыдан донат §e" + s.rank);
            s.target = null; s.rank = null;
        }
        open(p);
    }

    void clickCmds(Player p, int slot) {
        int i = idx(CMD_SLOTS, slot);
        if (i < 0 || i >= CMDINFO.length) return;
        p.closeInventory();
        String name = CMDINFO[i][0].toLowerCase();
        if (CMDINFO[i][2].equals("1")) {
            p.performCommand(name);
        } else {
            TextComponent c = new TextComponent("§e[Нажми] §f" + CMDINFO[i][1]);
            c.setClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/" + name + " "));
            p.spigot().sendMessage(c);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncPlayerChatEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        String k = input.remove(id);
        if (k == null) return;
        e.setCancelled(true);
        String m = e.getMessage().trim();
        S s = sess.get(id);
        if (s != null && !m.equalsIgnoreCase("отмена") && !m.isEmpty()) {
            if (k.equals("time")) {
                String t = m.split(" ")[0];
                if (Main.parse(t) < 0) e.getPlayer().sendMessage("§cНеверное время.");
                else s.time = t;
            } else s.reason = m;
        }
        Bukkit.getScheduler().runTask(pl, () -> open(e.getPlayer()));
    }
             }

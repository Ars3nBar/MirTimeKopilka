package ru.mirtime.kopilka;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

public class KopilkaGUI {

    public static class KopilkaHolder implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return null;
        }
    }

    private final MirTimeKopilkaPlugin plugin;

    public KopilkaGUI(MirTimeKopilkaPlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        Inventory inv = Bukkit.createInventory(new KopilkaHolder(), 27,
                plugin.colorize("&#00E5E8&lКОПИЛКА &8| &fВклад Mir-Time"));

        ItemStack border = createItem(Material.CYAN_STAINED_GLASS_PANE, "&b ", List.of());
        for (int i = 0; i < 27; i++) {
            inv.setItem(i, border);
        }

        KopilkaAccount account = plugin.getStorage().getOrCreate(player.getUniqueId(), player.getName());
        double playerMoney = plugin.getEconomy().getBalance(player);
        double rate = plugin.getConfig().getDouble("settings.interest-rate-percent", 1.5);
        double maxDeposit = plugin.getConfig().getDouble("settings.max-deposit", 10000000.0);
        int intervalSec = Math.max(60, plugin.getConfig().getInt("settings.interest-interval-seconds", 3600));
        long remainSec = Math.max(0L, intervalSec - account.getOnlineSecondsAccumulated());

        double q1 = plugin.getConfig().getDouble("settings.quick-amount-1", 1000.0);
        double q2 = plugin.getConfig().getDouble("settings.quick-amount-2", 10000.0);
        double q3 = plugin.getConfig().getDouble("settings.quick-amount-3", 100000.0);

        // Слот 4: Информация о вкладе
        inv.setItem(4, createItem(
                Material.NETHER_STAR,
                "&#00E5E8&lВАШ ВКЛАД В КОПИЛКЕ",
                List.of(
                        "&7В копилке: &#00E5E8" + plugin.formatMoney(account.getBalance()) + "$",
                        "&7Лимит вклада: &f" + plugin.formatMoney(maxDeposit) + "$",
                        "&7Ваш кошелёк: &a" + plugin.formatMoney(playerMoney) + "$",
                        "&7Начислено процентами: &b+" + plugin.formatMoney(account.getTotalInterestEarned()) + "$",
                        "",
                        "&7Ставка: &a+" + rate + "% &7за час онлайна",
                        "&7До следующей выплаты: &e" + formatTime(remainSec)
                )
        ));

        // Пополнение (слоты 10, 11, 12, 13)
        inv.setItem(10, createItem(
                Material.LIME_DYE,
                "&aПоложить +" + plugin.formatMoney(q1) + "$",
                List.of("&7Нажмите, чтобы внести монеты в копилку.")
        ));
        inv.setItem(11, createItem(
                Material.EMERALD,
                "&aПоложить +" + plugin.formatMoney(q2) + "$",
                List.of("&7Нажмите, чтобы внести монеты в копилку.")
        ));
        inv.setItem(12, createItem(
                Material.EMERALD_BLOCK,
                "&aПоложить +" + plugin.formatMoney(q3) + "$",
                List.of("&7Нажмите, чтобы внести монеты в копилку.")
        ));
        inv.setItem(13, createItem(
                Material.ANVIL,
                "&#00E5E8Ввести свою сумму",
                List.of("&7Нажмите, чтобы указать любую сумму в чате.")
        ));

        // Снятие (слоты 15, 16)
        long lockSec = plugin.getConfig().getLong("settings.early-withdraw-lock-seconds", 10800L);
        double feePercent = plugin.getConfig().getDouble("settings.early-withdraw-fee-percent", 5.0);
        long passedSec = (System.currentTimeMillis() - account.getLastDepositTimestamp()) / 1000L;
        boolean hasFee = account.getBalance() > 0 && passedSec < lockSec;

        List<String> withdrawLore = new ArrayList<>();
        withdrawLore.add("&7Доступно к снятию: &#00E5E8" + plugin.formatMoney(account.getBalance()) + "$");
        if (hasFee) {
            withdrawLore.add("&cДосрочное снятие: комиссия " + feePercent + "%");
            withdrawLore.add("&7Без комиссии через: &e" + formatTime(lockSec - passedSec));
        } else {
            withdrawLore.add("&aКомиссия при снятии: 0%");
        }

        inv.setItem(15, createItem(
                Material.GOLD_INGOT,
                "&eСнять 50% из копилки",
                withdrawLore
        ));
        inv.setItem(16, createItem(
                Material.CHEST,
                "&6Снять ВСЁ из копилки",
                withdrawLore
        ));

        player.openInventory(inv);
    }

    private ItemStack createItem(Material material, String name, List<String> loreLines) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(plugin.colorize(name));
            List<Component> lore = new ArrayList<>();
            for (String line : loreLines) {
                lore.add(plugin.colorize(line));
            }
            meta.lore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }

    private String formatTime(long totalSeconds) {
        long h = totalSeconds / 3600;
        long m = (totalSeconds % 3600) / 60;
        long s = totalSeconds % 60;
        if (h > 0) {
            return String.format("%dч %02dм", h, m);
        }
        return String.format("%dм %02dс", m, s);
    }
}

package ru.mirtime.kopilka;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class KopilkaListener implements Listener {

    private final MirTimeKopilkaPlugin plugin;
    private final Set<UUID> awaitingCustomAmount = ConcurrentHashMap.newKeySet();

    public KopilkaListener(MirTimeKopilkaPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof KopilkaGUI.KopilkaHolder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }

        plugin.markActive(player);
        int slot = event.getSlot();
        double q1 = plugin.getConfig().getDouble("settings.quick-amount-1", 1000.0);
        double q2 = plugin.getConfig().getDouble("settings.quick-amount-2", 10000.0);
        double q3 = plugin.getConfig().getDouble("settings.quick-amount-3", 100000.0);

        switch (slot) {
            case 10 -> handleDeposit(player, q1);
            case 11 -> handleDeposit(player, q2);
            case 12 -> handleDeposit(player, q3);
            case 13 -> {
                awaitingCustomAmount.add(player.getUniqueId());
                player.closeInventory();
                plugin.sendMsg(player, "enter-custom-amount");
            }
            case 15 -> handleWithdraw(player, 0.5);
            case 16 -> handleWithdraw(player, 1.0);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        if (!awaitingCustomAmount.remove(player.getUniqueId())) {
            return;
        }
        event.setCancelled(true);
        String msg = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();

        Bukkit.getScheduler().runTask(plugin, () -> {
            if (msg.equalsIgnoreCase("отмена") || msg.equalsIgnoreCase("cancel")) {
                plugin.sendMsg(player, "canceled");
                plugin.getGui().open(player);
                return;
            }
            double amount;
            try {
                amount = Double.parseDouble(msg.replace(",", ".").replace(" ", ""));
                if (amount <= 0 || Double.isNaN(amount) || Double.isInfinite(amount)) {
                    throw new NumberFormatException();
                }
            } catch (NumberFormatException e) {
                plugin.sendMsg(player, "invalid-amount");
                return;
            }
            handleDeposit(player, amount);
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        awaitingCustomAmount.remove(event.getPlayer().getUniqueId());
    }

    private void handleDeposit(Player player, double amount) {
        double minDeposit = plugin.getConfig().getDouble("settings.min-deposit", 1000.0);
        double maxDeposit = plugin.getConfig().getDouble("settings.max-deposit", 10000000.0);

        if (amount < minDeposit) {
            plugin.sendMsg(player, "min-deposit", "{amount}", plugin.formatMoney(minDeposit));
            return;
        }

        KopilkaAccount account = plugin.getStorage().getOrCreate(player.getUniqueId(), player.getName());
        if (account.getBalance() >= maxDeposit) {
            plugin.sendMsg(player, "max-deposit-reached", "{max}", plugin.formatMoney(maxDeposit));
            return;
        }

        double allowed = Math.min(amount, maxDeposit - account.getBalance());
        if (!plugin.getEconomy().has(player, allowed)) {
            plugin.sendMsg(player, "not-enough-money", "{amount}", plugin.formatMoney(allowed));
            return;
        }

        plugin.getEconomy().withdrawPlayer(player, allowed);
        account.setBalance(account.getBalance() + allowed);
        account.setLastDepositTimestamp(System.currentTimeMillis());
        plugin.getStorage().save();

        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.2f);
        plugin.sendMsg(player, "deposit-success",
                "{amount}", plugin.formatMoney(allowed),
                "{balance}", plugin.formatMoney(account.getBalance()));
        plugin.getGui().open(player);
    }

    private void handleWithdraw(Player player, double fraction) {
        KopilkaAccount account = plugin.getStorage().getOrCreate(player.getUniqueId(), player.getName());
        if (account.getBalance() <= 0.0) {
            plugin.sendMsg(player, "empty-kopilka");
            return;
        }

        double rawWithdraw = fraction >= 1.0
                ? account.getBalance()
                : Math.round(account.getBalance() * fraction * 100.0) / 100.0;

        long lockSec = plugin.getConfig().getLong("settings.early-withdraw-lock-seconds", 10800L);
        double feePercent = plugin.getConfig().getDouble("settings.early-withdraw-fee-percent", 5.0);
        long passedSec = (System.currentTimeMillis() - account.getLastDepositTimestamp()) / 1000L;

        double fee = 0.0;
        if (passedSec < lockSec && feePercent > 0.0) {
            fee = Math.round(rawWithdraw * (feePercent / 100.0) * 100.0) / 100.0;
        }

        double payout = Math.max(0.0, rawWithdraw - fee);
        account.setBalance(Math.max(0.0, account.getBalance() - rawWithdraw));
        plugin.getEconomy().depositPlayer(player, payout);
        plugin.getStorage().save();

        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.5f);
        plugin.sendMsg(player, "withdraw-success",
                "{amount}", plugin.formatMoney(payout),
                "{fee}", plugin.formatMoney(fee));
        plugin.getGui().open(player);
    }
}

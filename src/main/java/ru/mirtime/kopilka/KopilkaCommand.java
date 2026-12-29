package ru.mirtime.kopilka;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class KopilkaCommand implements CommandExecutor, TabCompleter {

    private final MirTimeKopilkaPlugin plugin;

    public KopilkaCommand(MirTimeKopilkaPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("Команда доступна только игрокам!");
                return true;
            }
            if (!player.hasPermission("mirtimekopilka.use")) {
                plugin.sendMsg(player, "no-permission");
                return true;
            }
            plugin.markActive(player);
            plugin.getGui().open(player);
            return true;
        }

        if (!sender.hasPermission("mirtimekopilka.admin")) {
            if (sender instanceof Player player) {
                plugin.sendMsg(player, "no-permission");
            } else {
                sender.sendMessage("Нет прав!");
            }
            return true;
        }

        String sub = args[0].toLowerCase();
        switch (sub) {
            case "reload" -> {
                plugin.reloadConfig();
                if (sender instanceof Player player) {
                    plugin.sendMsg(player, "reloaded");
                } else {
                    sender.sendMessage("MirTimeKopilka config reloaded.");
                }
                return true;
            }
            case "reset" -> {
                if (args.length < 2) {
                    sender.sendMessage("Использование: /" + label + " reset <*|ник>");
                    return true;
                }
                if (args[1].equals("*")) {
                    plugin.getStorage().resetAll();
                    if (sender instanceof Player player) {
                        plugin.sendMsg(player, "reset-all");
                    } else {
                        sender.sendMessage("Все копилки сброшены.");
                    }
                    return true;
                }
                KopilkaAccount target = plugin.getStorage().findByName(args[1]);
                if (target == null) {
                    if (sender instanceof Player player) {
                        plugin.sendMsg(player, "player-not-found");
                    } else {
                        sender.sendMessage("Игрок не найден.");
                    }
                    return true;
                }
                target.setBalance(0.0);
                target.setTotalInterestEarned(0.0);
                target.setOnlineSecondsAccumulated(0L);
                plugin.getStorage().save();
                if (sender instanceof Player player) {
                    plugin.sendMsg(player, "reset-player", "{player}", target.getPlayerName());
                } else {
                    sender.sendMessage("Копилка игрока сброшена.");
                }
                return true;
            }
            case "set" -> {
                if (args.length < 3) {
                    sender.sendMessage("Использование: /" + label + " set <ник> <сумма>");
                    return true;
                }
                KopilkaAccount target = plugin.getStorage().findByName(args[1]);
                if (target == null) {
                    if (sender instanceof Player player) {
                        plugin.sendMsg(player, "player-not-found");
                    } else {
                        sender.sendMessage("Игрок не найден.");
                    }
                    return true;
                }
                double amount;
                try {
                    amount = Double.parseDouble(args[2]);
                    if (amount < 0 || Double.isNaN(amount) || Double.isInfinite(amount)) {
                        throw new NumberFormatException();
                    }
                } catch (NumberFormatException e) {
                    if (sender instanceof Player player) {
                        plugin.sendMsg(player, "invalid-amount");
                    } else {
                        sender.sendMessage("Некорректная сумма.");
                    }
                    return true;
                }
                target.setBalance(amount);
                target.setLastDepositTimestamp(System.currentTimeMillis());
                plugin.getStorage().save();
                if (sender instanceof Player player) {
                    plugin.sendMsg(player, "set-player",
                            "{player}", target.getPlayerName(),
                            "{amount}", plugin.formatMoney(amount));
                } else {
                    sender.sendMessage("Баланс установлен.");
                }
                return true;
            }
            default -> {
                sender.sendMessage("Использование: /" + label + " [reload|reset|set]");
                return true;
            }
        }
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (!sender.hasPermission("mirtimekopilka.admin")) {
            return List.of();
        }
        if (args.length == 1) {
            return filter(List.of("reload", "reset", "set"), args[0]);
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("reset") || args[0].equalsIgnoreCase("set"))) {
            List<String> names = new ArrayList<>();
            if (args[0].equalsIgnoreCase("reset")) {
                names.add("*");
            }
            for (KopilkaAccount acc : plugin.getStorage().getAllAccounts()) {
                if (acc.getPlayerName() != null) {
                    names.add(acc.getPlayerName());
                }
            }
            return filter(names, args[1]);
        }
        return List.of();
    }

    private List<String> filter(List<String> options, String prefix) {
        String lower = prefix.toLowerCase();
        List<String> result = new ArrayList<>();
        for (String opt : options) {
            if (opt.toLowerCase().startsWith(lower)) {
                result.add(opt);
            }
        }
        return result;
    }
}

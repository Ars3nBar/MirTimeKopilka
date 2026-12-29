package ru.mirtime.kopilka;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MirTimeKopilkaPlugin extends JavaPlugin {

    private static final Pattern HEX_PATTERN = Pattern.compile("&#([A-Fa-f0-9]{6})");
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.builder()
            .character('&')
            .hexColors()
            .useUnusualXRepeatedCharacterHexFormat()
            .build();

    private Economy economy;
    private KopilkaStorage storage;
    private KopilkaGUI gui;
    private final Map<UUID, Long> lastActivityMap = new ConcurrentHashMap<>();
    private final Map<UUID, Location> lastLocationMap = new ConcurrentHashMap<>();
    private final DecimalFormat moneyFormat;

    public MirTimeKopilkaPlugin() {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
        symbols.setGroupingSeparator(' ');
        this.moneyFormat = new DecimalFormat("#,##0.##", symbols);
    }

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if (!setupEconomy()) {
            getLogger().severe("Vault или плагин экономики не найден! Отключение MirTimeKopilka...");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        this.storage = new KopilkaStorage(this);
        this.storage.load();
        this.gui = new KopilkaGUI(this);

        KopilkaCommand commandExecutor = new KopilkaCommand(this);
        if (getCommand("kopilka") != null) {
            getCommand("kopilka").setExecutor(commandExecutor);
            getCommand("kopilka").setTabCompleter(commandExecutor);
        }

        getServer().getPluginManager().registerEvents(new KopilkaListener(this), this);

        // Таймер начисления процентов за онлайн и анти-АФК (раз в 10 секунд)
        Bukkit.getScheduler().runTaskTimer(this, this::tickOnlineInterest, 200L, 200L);
        // Автосохранение каждые 5 минут
        Bukkit.getScheduler().runTaskTimerAsynchronously(this, () -> storage.save(), 6000L, 6000L);

        getLogger().info("MirTimeKopilka успешно запущен!");
    }

    @Override
    public void onDisable() {
        if (storage != null) {
            storage.save();
        }
    }

    private boolean setupEconomy() {
        if (getServer().getPluginManager().getPlugin("Vault") == null) {
            return false;
        }
        RegisteredServiceProvider<Economy> rsp = getServer().getServicesManager().getRegistration(Economy.class);
        if (rsp == null) {
            return false;
        }
        economy = rsp.getProvider();
        return economy != null;
    }

    private void tickOnlineInterest() {
        int intervalSeconds = Math.max(60, getConfig().getInt("settings.interest-interval-seconds", 3600));
        double ratePercent = getConfig().getDouble("settings.interest-rate-percent", 1.5);
        double maxDeposit = getConfig().getDouble("settings.max-deposit", 10000000.0);
        int antiAfkSeconds = getConfig().getInt("settings.anti-afk-seconds", 300);
        long now = System.currentTimeMillis();

        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID uuid = player.getUniqueId();
            Location currentLoc = player.getLocation();
            Location prevLoc = lastLocationMap.get(uuid);

            if (prevLoc == null || prevLoc.getWorld() != currentLoc.getWorld()
                    || prevLoc.distanceSquared(currentLoc) > 0.25) {
                lastActivityMap.put(uuid, now);
                lastLocationMap.put(uuid, currentLoc.clone());
            }

            long lastActive = lastActivityMap.getOrDefault(uuid, now);
            if ((now - lastActive) / 1000L > antiAfkSeconds) {
                continue;
            }

            KopilkaAccount account = storage.getOrCreate(uuid, player.getName());
            if (account.getBalance() <= 0.0 || account.getBalance() >= maxDeposit) {
                continue;
            }

            account.addOnlineSeconds(10L);
            if (account.getOnlineSecondsAccumulated() >= intervalSeconds) {
                account.setOnlineSecondsAccumulated(0L);
                double interest = Math.round(account.getBalance() * (ratePercent / 100.0) * 100.0) / 100.0;
                if (interest > 0.0) {
                    double newBalance = Math.min(maxDeposit, account.getBalance() + interest);
                    double actualAdded = newBalance - account.getBalance();
                    if (actualAdded > 0.0) {
                        account.setBalance(newBalance);
                        account.setTotalInterestEarned(account.getTotalInterestEarned() + actualAdded);
                        sendMsg(player, "interest-paid",
                                "{amount}", formatMoney(actualAdded),
                                "{rate}", String.valueOf(ratePercent));
                    }
                }
            }
        }
    }

    public void markActive(Player player) {
        lastActivityMap.put(player.getUniqueId(), System.currentTimeMillis());
    }

    public String formatMoney(double amount) {
        return moneyFormat.format(amount);
    }

    public Component colorize(String text) {
        if (text == null || text.isEmpty()) {
            return Component.empty();
        }
        Matcher matcher = HEX_PATTERN.matcher(text);
        StringBuffer buffer = new StringBuffer();
        while (matcher.find()) {
            matcher.appendReplacement(buffer, "&#" + matcher.group(1));
        }
        matcher.appendTail(buffer);
        return LEGACY.deserialize(buffer.toString());
    }

    public void sendMsg(Player player, String key, String... replacements) {
        String prefix = getConfig().getString("messages.prefix", "&#00E5E8&lКОПИЛКА &8» &f");
        String raw = getConfig().getString("messages." + key, "");
        if (raw.isEmpty()) {
            return;
        }
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            raw = raw.replace(replacements[i], replacements[i + 1]);
        }
        player.sendMessage(colorize(prefix + raw));
    }

    public Economy getEconomy() {
        return economy;
    }

    public KopilkaStorage getStorage() {
        return storage;
    }

    public KopilkaGUI getGui() {
        return gui;
    }
}

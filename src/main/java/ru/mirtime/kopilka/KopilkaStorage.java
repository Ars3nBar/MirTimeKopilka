package ru.mirtime.kopilka;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class KopilkaStorage {

    private final MirTimeKopilkaPlugin plugin;
    private final File dataFile;
    private final Map<UUID, KopilkaAccount> accounts = new ConcurrentHashMap<>();

    public KopilkaStorage(MirTimeKopilkaPlugin plugin) {
        this.plugin = plugin;
        this.dataFile = new File(plugin.getDataFolder(), "data.yml");
    }

    public void load() {
        accounts.clear();
        if (!dataFile.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(dataFile);
        ConfigurationSection section = yaml.getConfigurationSection("accounts");
        if (section == null) {
            return;
        }
        for (String key : section.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(key);
                String name = section.getString(key + ".name", "Unknown");
                double balance = section.getDouble(key + ".balance", 0.0);
                double earned = section.getDouble(key + ".total-interest", 0.0);
                long lastDeposit = section.getLong(key + ".last-deposit", 0L);
                long onlineSeconds = section.getLong(key + ".online-seconds", 0L);
                accounts.put(uuid, new KopilkaAccount(uuid, name, balance, earned, lastDeposit, onlineSeconds));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    public synchronized void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (KopilkaAccount account : accounts.values()) {
            String path = "accounts." + account.getUuid();
            yaml.set(path + ".name", account.getPlayerName());
            yaml.set(path + ".balance", account.getBalance());
            yaml.set(path + ".total-interest", account.getTotalInterestEarned());
            yaml.set(path + ".last-deposit", account.getLastDepositTimestamp());
            yaml.set(path + ".online-seconds", account.getOnlineSecondsAccumulated());
        }
        try {
            if (!plugin.getDataFolder().exists()) {
                plugin.getDataFolder().mkdirs();
            }
            yaml.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Не удалось сохранить data.yml: " + e.getMessage());
        }
    }

    public KopilkaAccount getOrCreate(UUID uuid, String name) {
        KopilkaAccount account = accounts.computeIfAbsent(
                uuid,
                id -> new KopilkaAccount(id, name, 0.0, 0.0, 0L, 0L)
        );
        if (name != null && !name.isEmpty()) {
            account.setPlayerName(name);
        }
        return account;
    }

    public KopilkaAccount findByName(String name) {
        if (name == null) {
            return null;
        }
        for (KopilkaAccount account : accounts.values()) {
            if (account.getPlayerName() != null && account.getPlayerName().equalsIgnoreCase(name)) {
                return account;
            }
        }
        return null;
    }

    public void resetAll() {
        for (KopilkaAccount account : accounts.values()) {
            account.setBalance(0.0);
            account.setTotalInterestEarned(0.0);
            account.setLastDepositTimestamp(0L);
            account.setOnlineSecondsAccumulated(0L);
        }
        save();
    }

    public Collection<KopilkaAccount> getAllAccounts() {
        return accounts.values();
    }
}

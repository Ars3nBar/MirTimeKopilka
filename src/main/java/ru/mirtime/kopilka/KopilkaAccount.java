package ru.mirtime.kopilka;

import java.util.UUID;

public class KopilkaAccount {

    private final UUID uuid;
    private String playerName;
    private double balance;
    private double totalInterestEarned;
    private long lastDepositTimestamp;
    private long onlineSecondsAccumulated;

    public KopilkaAccount(UUID uuid, String playerName, double balance, double totalInterestEarned,
                          long lastDepositTimestamp, long onlineSecondsAccumulated) {
        this.uuid = uuid;
        this.playerName = playerName;
        this.balance = Math.max(0.0, balance);
        this.totalInterestEarned = Math.max(0.0, totalInterestEarned);
        this.lastDepositTimestamp = lastDepositTimestamp;
        this.onlineSecondsAccumulated = Math.max(0L, onlineSecondsAccumulated);
    }

    public UUID getUuid() {
        return uuid;
    }

    public String getPlayerName() {
        return playerName;
    }

    public void setPlayerName(String playerName) {
        this.playerName = playerName;
    }

    public double getBalance() {
        return balance;
    }

    public void setBalance(double balance) {
        this.balance = Math.max(0.0, balance);
    }

    public double getTotalInterestEarned() {
        return totalInterestEarned;
    }

    public void setTotalInterestEarned(double totalInterestEarned) {
        this.totalInterestEarned = Math.max(0.0, totalInterestEarned);
    }

    public long getLastDepositTimestamp() {
        return lastDepositTimestamp;
    }

    public void setLastDepositTimestamp(long lastDepositTimestamp) {
        this.lastDepositTimestamp = lastDepositTimestamp;
    }

    public long getOnlineSecondsAccumulated() {
        return onlineSecondsAccumulated;
    }

    public void setOnlineSecondsAccumulated(long onlineSecondsAccumulated) {
        this.onlineSecondsAccumulated = Math.max(0L, onlineSecondsAccumulated);
    }

    public void addOnlineSeconds(long seconds) {
        this.onlineSecondsAccumulated += Math.max(0L, seconds);
    }
}

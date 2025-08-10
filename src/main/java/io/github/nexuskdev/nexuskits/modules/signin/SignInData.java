package io.github.nexuskdev.nexuskits.modules.signin;

import java.time.LocalDate;
import java.util.UUID;

// 使用 Lombok 可以极大地简化这个类，但为了清晰，我们手动编写
public class SignInData {
    private final UUID uuid;
    private String username;
    private LocalDate lastSignInDate;
    private int totalDays;
    private int consecutiveDays;

    public SignInData(UUID uuid, String username, LocalDate lastSignInDate, int totalDays, int consecutiveDays) {
        this.uuid = uuid;
        this.username = username;
        this.lastSignInDate = lastSignInDate;
        this.totalDays = totalDays;
        this.consecutiveDays = consecutiveDays;
    }

    // Getters
    public UUID getUuid() { return uuid; }
    public String getUsername() { return username; }
    public LocalDate getLastSignInDate() { return lastSignInDate; }
    public int getTotalDays() { return totalDays; }
    public int getConsecutiveDays() { return consecutiveDays; }

    // Setters - 用于更新数据
    public void setUsername(String username) { this.username = username; }
    public void setLastSignInDate(LocalDate lastSignInDate) { this.lastSignInDate = lastSignInDate; }
    public void setTotalDays(int totalDays) { this.totalDays = totalDays; }
    public void setConsecutiveDays(int consecutiveDays) { this.consecutiveDays = consecutiveDays; }
}
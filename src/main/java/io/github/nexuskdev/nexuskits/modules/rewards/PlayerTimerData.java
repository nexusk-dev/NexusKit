package io.github.nexuskdev.nexuskits.modules.rewards;

import java.sql.Timestamp;

public class PlayerTimerData {
    private final String timerId;
    private long secondsPlayed;
    private Timestamp lastUpdate;
    private Timestamp periodStart;

    public PlayerTimerData(String timerId, long secondsPlayed, Timestamp lastUpdate, Timestamp periodStart) {
        this.timerId = timerId;
        this.secondsPlayed = secondsPlayed;
        this.lastUpdate = lastUpdate;
        this.periodStart = periodStart;
    }

    // --- Getters ---
    public String getTimerId() { return timerId; }
    public long getSecondsPlayed() { return secondsPlayed; }
    public Timestamp getLastUpdate() { return lastUpdate; }
    public Timestamp getPeriodStart() { return periodStart; }

    // --- Setters ---
    public void setSecondsPlayed(long secondsPlayed) { this.secondsPlayed = secondsPlayed; }
    public void setLastUpdate(Timestamp lastUpdate) { this.lastUpdate = lastUpdate; }
    public void setPeriodStart(Timestamp periodStart) { this.periodStart = periodStart; }
}
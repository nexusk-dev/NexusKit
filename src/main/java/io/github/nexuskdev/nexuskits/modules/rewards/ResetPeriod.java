package io.github.nexuskdev.nexuskits.modules.rewards;

public enum ResetPeriod {
    NEVER,
    DAILY,
    WEEKLY,
    MONTHLY; // 暂未实现，为未来保留

    public static ResetPeriod fromString(String s) {
        try {
            return valueOf(s.toUpperCase());
        } catch (IllegalArgumentException e) {
            return NEVER; // 默认值
        }
    }
}
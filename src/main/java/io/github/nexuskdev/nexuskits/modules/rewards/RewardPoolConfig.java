package io.github.nexuskdev.nexuskits.modules.rewards;

import java.util.List;

public record RewardPoolConfig(String id, String timerId, ResetPeriod resetPeriod, List<RewardItem> rewards) {}
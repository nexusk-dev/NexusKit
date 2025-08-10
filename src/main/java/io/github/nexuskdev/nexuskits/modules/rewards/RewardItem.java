package io.github.nexuskdev.nexuskits.modules.rewards;

import java.util.List;

public record RewardItem(String id, int time, List<String> commands) {}
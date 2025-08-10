package io.github.nexuskdev.nexuskits.modules.rewards;

import java.sql.Timestamp;

public class PlayerRewardClaim {
    private final String rewardId;
    private final String poolId;
    private final Timestamp lastClaimTime;

    public PlayerRewardClaim(String rewardId, String poolId, Timestamp lastClaimTime) {
        this.rewardId = rewardId;
        this.poolId = poolId;
        this.lastClaimTime = lastClaimTime;
    }

    public String getRewardId() { return rewardId; }
    public String getPoolId() { return poolId; }
    public Timestamp getLastClaimTime() { return lastClaimTime; }
}
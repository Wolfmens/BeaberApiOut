package model.request;

import java.math.BigDecimal;

public record DailyLimit(BigDecimal value, BigDecimal signalThreshold) {
}

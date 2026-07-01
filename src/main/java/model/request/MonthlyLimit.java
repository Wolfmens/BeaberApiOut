package model.request;

import java.math.BigDecimal;

public record MonthlyLimit(BigDecimal value, BigDecimal signalThreshold) {
}

package model.request;

import java.math.BigDecimal;

public record AbsoluteLimit(BigDecimal value, BigDecimal signalThreshold) { }

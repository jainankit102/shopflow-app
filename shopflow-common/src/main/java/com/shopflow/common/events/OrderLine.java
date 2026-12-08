package com.shopflow.common.events;

import java.math.BigDecimal;

/** One line of an order, as carried inside events. */
public record OrderLine(String sku, int quantity, BigDecimal unitPrice) {
}

package it.maurizioc.marf.service;

import java.util.List;

import it.maurizioc.marf.model.Order;

public record OrderPlacementResult(Order order, List<OrderLineResult> lines) {

    public OrderPlacementResult {
        lines = List.copyOf(lines);
    }
}

package it.maurizioc.marf.service;

public record OrderLineResult(Long productId, int requestedQuantity, int acceptedQuantity) {
}

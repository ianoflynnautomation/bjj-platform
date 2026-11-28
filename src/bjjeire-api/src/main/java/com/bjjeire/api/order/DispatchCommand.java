package com.bjjeire.api.order;

import jakarta.validation.constraints.Size;

/** Marks an order sent (#6019). The tracking reference is optional and goes in the shopper's mail. */
public record DispatchCommand(@Size(max = 100) String trackingReference) {}

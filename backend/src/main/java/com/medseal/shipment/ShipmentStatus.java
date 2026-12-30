package com.medseal.shipment;

public enum ShipmentStatus {
    CREATED,
    IN_TRANSIT,
    DELIVERED,
    SEALED;

    public boolean canTransitionTo(ShipmentStatus next) {
        return switch (this) {
            case CREATED -> next == IN_TRANSIT;
            case IN_TRANSIT -> next == DELIVERED;
            case DELIVERED -> next == SEALED;
            case SEALED -> false;
        };
    }
}

package com.xyp.gtneverreset.common.wireless;

import java.util.UUID;

import tectech.mechanics.dataTransport.QuantumDataPacket;

public interface WirelessComputationEndpoint {

    UUID gtnr$computationLink();

    void gtnr$setComputationLink(UUID id);

    default void gtnr$receiveComputation(QuantumDataPacket packet) {}
}

package com.enterprise.wms.dto;

import java.util.List;

public class PickPathDtos {

    public record PickPathRequest(
            List<BinCoordinate> binLocations
    ) {}

    public record BinCoordinate(
            Long locationId,
            int x,
            int y
    ) {}

    public record PickPathResponse(
            List<BinCoordinate> optimizedSequence,
            int totalManhattanDistance,
            int originalDistance,
            double savingsPercent
    ) {}
}

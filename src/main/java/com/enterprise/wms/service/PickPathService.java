package com.enterprise.wms.service;

import com.enterprise.wms.dto.PickPathDtos.BinCoordinate;
import com.enterprise.wms.dto.PickPathDtos.PickPathRequest;
import com.enterprise.wms.dto.PickPathDtos.PickPathResponse;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Pick-path optimization using nearest-neighbor TSP heuristic with Manhattan distance.
 * Manhattan distance is used because warehouse workers cannot walk through physical racks:
 * D = |x1 - x2| + |y1 - y2|
 */
@Service
public class PickPathService {

    public PickPathResponse optimizePath(PickPathRequest request) {
        List<BinCoordinate> bins = request.binLocations();
        if (bins == null || bins.size() <= 1) {
            return new PickPathResponse(bins != null ? bins : List.of(), 0, 0, 0.0);
        }

        // Calculate original (unoptimized) distance
        int originalDistance = calculateTotalDistance(bins);

        // Nearest-neighbor TSP heuristic
        List<BinCoordinate> optimized = nearestNeighborTsp(bins);

        // Calculate optimized distance
        int optimizedDistance = calculateTotalDistance(optimized);

        double savings = originalDistance > 0
                ? ((originalDistance - optimizedDistance) * 100.0 / originalDistance)
                : 0.0;

        return new PickPathResponse(optimized, optimizedDistance, originalDistance,
                Math.round(savings * 100.0) / 100.0);
    }

    /**
     * Nearest-neighbor TSP: Start from first bin, always move to closest unvisited bin.
     * Time complexity: O(n^2). Produces routes typically within 15-25% of optimal.
     */
    private List<BinCoordinate> nearestNeighborTsp(List<BinCoordinate> bins) {
        int n = bins.size();
        boolean[] visited = new boolean[n];
        List<BinCoordinate> route = new ArrayList<>(n);

        // Start from the first bin (depot/origin)
        int current = 0;
        visited[current] = true;
        route.add(bins.get(current));

        for (int step = 1; step < n; step++) {
            int nearest = -1;
            int nearestDist = Integer.MAX_VALUE;

            for (int j = 0; j < n; j++) {
                if (!visited[j]) {
                    int dist = manhattanDistance(bins.get(current), bins.get(j));
                    if (dist < nearestDist) {
                        nearestDist = dist;
                        nearest = j;
                    }
                }
            }

            if (nearest >= 0) {
                visited[nearest] = true;
                route.add(bins.get(nearest));
                current = nearest;
            }
        }

        // Apply 2-opt improvement pass
        route = twoOptImprove(route);

        return route;
    }

    /**
     * 2-opt local search improvement: Iteratively reverse segments to reduce total distance.
     * This typically improves nearest-neighbor solutions by an additional 5-10%.
     */
    private List<BinCoordinate> twoOptImprove(List<BinCoordinate> route) {
        int n = route.size();
        if (n < 4) return route;

        boolean improved = true;
        List<BinCoordinate> bestRoute = new ArrayList<>(route);

        while (improved) {
            improved = false;
            for (int i = 0; i < n - 2; i++) {
                for (int j = i + 2; j < n; j++) {
                    int currentDist = manhattanDistance(bestRoute.get(i), bestRoute.get(i + 1))
                            + (j + 1 < n ? manhattanDistance(bestRoute.get(j), bestRoute.get(j + 1)) : 0);
                    int newDist = manhattanDistance(bestRoute.get(i), bestRoute.get(j))
                            + (j + 1 < n ? manhattanDistance(bestRoute.get(i + 1), bestRoute.get(j + 1)) : 0);

                    if (newDist < currentDist) {
                        // Reverse the segment between i+1 and j
                        List<BinCoordinate> newRoute = new ArrayList<>(bestRoute.subList(0, i + 1));
                        List<BinCoordinate> reversed = new ArrayList<>(bestRoute.subList(i + 1, j + 1));
                        java.util.Collections.reverse(reversed);
                        newRoute.addAll(reversed);
                        if (j + 1 < n) {
                            newRoute.addAll(bestRoute.subList(j + 1, n));
                        }
                        bestRoute = newRoute;
                        improved = true;
                    }
                }
            }
        }
        return bestRoute;
    }

    private int manhattanDistance(BinCoordinate a, BinCoordinate b) {
        return Math.abs(a.x() - b.x()) + Math.abs(a.y() - b.y());
    }

    private int calculateTotalDistance(List<BinCoordinate> route) {
        int total = 0;
        for (int i = 0; i < route.size() - 1; i++) {
            total += manhattanDistance(route.get(i), route.get(i + 1));
        }
        return total;
    }
}

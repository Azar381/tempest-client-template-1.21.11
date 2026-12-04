package com.tempestwings;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Small A* over standable blocks, for the practice bot. No Minecraft imports, so it is checked outside the game
 * (tools/ci/PathFinderCheck.java). Steps up one block, drops up to three, never cuts a corner diagonally.
 */
public final class PathFinder {
    private PathFinder() {}

    public interface Grid {
        /** True if an entity can stand with its feet in this block (two blocks of room, floor underneath). */
        boolean standable(int x, int y, int z);

        /** True if this block does not obstruct a body (used for head room while jumping up). */
        boolean clear(int x, int y, int z);
    }

    public record Node(int x, int y, int z) {}

    private record Open(Node node, double score) {}

    private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    /**
     * The nodes to walk, excluding the start. If the goal is not reached within {@code budget} expansions, the path
     * leads to the closest block found, so the caller still makes progress. Empty if nothing gets closer.
     */
    public static List<Node> find(Grid grid, Node start, Node goal, int budget) {
        Map<Node, Node> from = new HashMap<>();
        Map<Node, Double> cost = new HashMap<>();
        PriorityQueue<Open> open = new PriorityQueue<>((a, b) -> Double.compare(a.score(), b.score()));
        cost.put(start, 0.0);
        open.add(new Open(start, dist(start, goal)));
        Node best = start;
        double bestDist = dist(start, goal);

        while (!open.isEmpty() && budget-- > 0) {
            Node n = open.poll().node();
            double d = dist(n, goal);
            if (d < bestDist) {
                bestDist = d;
                best = n;
            }
            if (n.equals(goal)) {
                best = n;
                break;
            }
            for (int[] dir : DIRS) {
                Node next = step(grid, n, dir[0], dir[1]);
                if (next == null) {
                    continue;
                }
                double c = cost.get(n) + (dir[0] != 0 && dir[1] != 0 ? 1.414 : 1.0) + Math.abs(next.y() - n.y()) * 0.5;
                if (c < cost.getOrDefault(next, Double.MAX_VALUE)) {
                    cost.put(next, c);
                    from.put(next, n);
                    open.add(new Open(next, c + dist(next, goal)));
                }
            }
        }

        List<Node> path = new ArrayList<>();
        for (Node n = best; n != null && !n.equals(start); n = from.get(n)) {
            path.add(0, n);
        }
        return path;
    }

    private static Node step(Grid g, Node n, int dx, int dz) {
        int x = n.x() + dx;
        int z = n.z() + dz;
        boolean diagonal = dx != 0 && dz != 0;
        if (diagonal && (!g.standable(n.x() + dx, n.y(), n.z()) || !g.standable(n.x(), n.y(), n.z() + dz))) {
            return null;
        }
        if (g.standable(x, n.y(), z)) {
            return new Node(x, n.y(), z);
        }
        if (diagonal) {
            return null;
        }
        // up one: needs head room above where we are now
        if (g.standable(x, n.y() + 1, z) && g.clear(n.x(), n.y() + 2, n.z())) {
            return new Node(x, n.y() + 1, z);
        }
        // down: the column we step into must be open on the way
        if (g.clear(x, n.y(), z) && g.clear(x, n.y() + 1, z)) {
            for (int drop = 1; drop <= 3; drop++) {
                if (g.standable(x, n.y() - drop, z)) {
                    return new Node(x, n.y() - drop, z);
                }
                if (!g.clear(x, n.y() - drop, z)) {
                    break;
                }
            }
        }
        return null;
    }

    private static double dist(Node a, Node b) {
        double dx = a.x() - b.x();
        double dy = a.y() - b.y();
        double dz = a.z() - b.z();
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}

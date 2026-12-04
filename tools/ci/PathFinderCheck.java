import com.tempestwings.PathFinder;
import com.tempestwings.PathFinder.Node;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Flat floor at y=0 with solid blocks listed in a set. Run with java -ea. */
public class PathFinderCheck {
    static PathFinder.Grid world(Set<Node> solid) {
        return new PathFinder.Grid() {
            boolean solidAt(int x, int y, int z) { return y < 0 || solid.contains(new Node(x, y, z)); }
            public boolean clear(int x, int y, int z) { return !solidAt(x, y, z); }
            public boolean standable(int x, int y, int z) {
                return clear(x, y, z) && clear(x, y + 1, z) && solidAt(x, y - 1, z);
            }
        };
    }

    public static void main(String[] args) {
        Node start = new Node(0, 0, 0);
        Node goal = new Node(6, 0, 0);
        assert PathFinder.find(world(Set.of()), start, goal, 500).size() == 6 : "straight line";

        Set<Node> wall = new HashSet<>();
        for (int z = -3; z <= 3; z++) for (int y = 0; y < 3; y++) wall.add(new Node(3, y, z));
        List<Node> around = PathFinder.find(world(wall), start, goal, 2000);
        assert around.get(around.size() - 1).equals(goal) : "goes around a wall";
        assert around.stream().noneMatch(wall::contains) : "never walks through";

        Set<Node> step = new HashSet<>();
        for (int z = -9; z <= 9; z++) step.add(new Node(3, 0, z));
        List<Node> over = PathFinder.find(world(step), start, goal, 2000);
        assert over.contains(new Node(3, 1, 0)) : "jumps a one-block step";

        Set<Node> box = new HashSet<>();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
            if (x != 0 || z != 0) for (int y = 0; y < 3; y++) box.add(new Node(x, y, z));
        assert PathFinder.find(world(box), start, goal, 500).isEmpty() : "boxed in";
        System.out.println("PathFinder: OK");
    }
}

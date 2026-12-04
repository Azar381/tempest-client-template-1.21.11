import com.tempestwings.WingGeometry;
import com.tempestwings.WingModel;
import com.tempestwings.WingModels;

/** Builds every style's solid wing outside the game and checks the mesh is sane. Run with java -ea. */
public class Wings3dCheck {
    private static int quads;
    private static float minZ;
    private static float maxZ;
    private static float torsoMinZ;

    public static void main(String[] args) {
        for (WingModels.Def def : WingModels.all()) {
            for (float open : new float[]{0.05f, 0.5f, 1f}) {
                for (WingModel.Part part : WingModel.Part.values()) {
                    quads = 0;
                    minZ = 99;
                    maxZ = -99;
                    torsoMinZ = 99;
                    for (int side = -1; side <= 1; side += 2) {
                        def.model().build3d(new WingGeometry.Pose(open, 0f, 1.2f, 0.05f), WingGeometry.Layer.MAIN,
                                side, 1f, 0.035f, part, (p, uv, s) -> {
                            quads++;
                            for (int k = 0; k < 4; k++) {
                                float x = p[k * 3], y = p[k * 3 + 1], z = p[k * 3 + 2];
                                assert Float.isFinite(x) && Float.isFinite(y) && Float.isFinite(z) : "not finite";
                                assert Float.isFinite(uv[k * 2]) && Float.isFinite(uv[k * 2 + 1]) : "bad uv";
                                minZ = Math.min(minZ, z);
                                maxZ = Math.max(maxZ, z);
                                if (Math.abs(x) < 0.25f && y > 0f && y < 0.75f) {
                                    torsoMinZ = Math.min(torsoMinZ, z);
                                }
                            }
                        });
                    }
                    assert quads > 0 : def.id() + " has no " + part;
                    assert maxZ - minZ > 0.02f : def.id() + " " + part + " is flat";
                    if (open == 1f) {
                        // the player's back is at z = 0.125; the renderer adds another 0.05
                        System.out.printf("%-8s %-4s quads=%4d depth=%.3f torso-min-z=%.3f%n", def.id(), part, quads,
                                maxZ - minZ, torsoMinZ);
                        assert torsoMinZ > 0.07f : def.id() + " " + part + " sinks into the body: " + torsoMinZ;
                    }
                }
            }
        }
        System.out.println("Wings3d: OK");
    }
}

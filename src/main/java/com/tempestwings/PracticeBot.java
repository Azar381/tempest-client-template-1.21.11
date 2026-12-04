package com.tempestwings;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.MannequinEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/**
 * Movement practice bot. It is a vanilla mannequin (player model, not a mob), so it can be spawned on Peaceful,
 * and this class moves it on the integrated server.
 *
 * <p>Private singleplayer worlds only: there is no way to spawn it on a multiplayer server, and it is removed
 * if the world is opened to LAN. It does not attack.
 */
public final class PracticeBot {
    private PracticeBot() {}

    public static final String TAG = "tempest_practice_bot";

    public static final List<String> MODES = List.of("Follow", "Stand still", "Patrol", "Strafe", "Jump");
    public static final List<String> KITS = List.of("None", "Iron", "Diamond", "Netherite");
    public static final List<String> PRESETS = List.of("Target dummy", "Chaser", "Strafer", "Jumper", "Patroller");

    private static final int FOLLOW = 0;
    private static final int PATROL = 2;
    private static final int STRAFE = 3;
    private static final int JUMP = 4;

    /** Vanilla walking speed in blocks per tick. */
    private static final double WALK = 0.2158;
    private static final double JUMP_VELOCITY = 0.42;

    // all fields below belong to the server thread; "wanted" is also read by the menu
    private static volatile boolean wanted;
    private static MannequinEntity bot;
    private static UUID ownerId;
    private static BlockPos anchor;
    private static int respawnIn;
    private static final List<Entity> leftovers = new ArrayList<>();

    private static List<PathFinder.Node> path = List.of();
    private static int pathIndex;
    private static int repathIn;
    private static int patrolLeg;
    private static int strafeDir = 1;
    private static int strafeIn;
    private static Vec3d lastPos = Vec3d.ZERO;
    private static int stuckTicks;

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(PracticeBot::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> clear());
        // a bot saved by a crash comes back as a plain mannequin: remove it
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity != bot && entity.getCommandTags().contains(TAG)) {
                leftovers.add(entity);
            }
        });
    }

    public static boolean active() {
        return wanted;
    }

    public static void applyPreset(int preset) {
        switch (preset) {
            case 1 -> set(FOLLOW, 130, false);
            case 2 -> set(STRAFE, 100, true);
            case 3 -> set(JUMP, 100, false);
            case 4 -> set(PATROL, 100, false);
            default -> set(1, 100, false);
        }
        WingConfig.save();
    }

    private static void set(int mode, int speed, boolean jumps) {
        WingConfig.botMode = mode;
        WingConfig.botSpeedPct = speed;
        WingConfig.botRandomJumps = jumps;
    }

    // ---------------------------------------------------------------- menu actions (client thread)

    /** Spawns the bot, or moves the existing one back in front of you. */
    public static void summon(MinecraftClient mc) {
        IntegratedServer server = serverFor(mc);
        if (server == null) {
            return;
        }
        UUID id = mc.player.getUuid();
        server.execute(() -> {
            ServerPlayerEntity owner = server.getPlayerManager().getPlayer(id);
            if (owner == null) {
                return;
            }
            discard();
            ownerId = id;
            wanted = true;
            spawn(owner);
        });
    }

    public static void remove(MinecraftClient mc) {
        IntegratedServer server = serverFor(mc);
        if (server == null) {
            return;
        }
        server.execute(PracticeBot::clear);
        mc.player.sendMessage(Text.literal("Practice bot removed"), true);
    }

    private static IntegratedServer serverFor(MinecraftClient mc) {
        if (mc.player == null) {
            return null;
        }
        IntegratedServer server = mc.getServer();
        if (server == null) {
            mc.player.sendMessage(Text.literal("Practice bot: only available in your own singleplayer world"), false);
            return null;
        }
        if (server.isRemote()) {
            mc.player.sendMessage(Text.literal("Practice bot: not available while the world is open to LAN"), false);
            return null;
        }
        return server;
    }

    // ---------------------------------------------------------------- lifecycle (server thread)

    private static void clear() {
        wanted = false;
        discard();
        leftovers.clear();
    }

    private static void discard() {
        if (bot != null && !bot.isRemoved()) {
            bot.discard();
        }
        bot = null;
        path = List.of();
        respawnIn = 0;
    }

    private static boolean spawn(ServerPlayerEntity owner) {
        ServerWorld world = (ServerWorld) owner.getEntityWorld();
        double yaw = Math.toRadians(owner.getYaw());
        BlockPos wish = BlockPos.ofFloored(owner.getX() - Math.sin(yaw) * 3, owner.getY(), owner.getZ() + Math.cos(yaw) * 3);
        BlockPos spot = standableNear(new WorldGrid(world), wish);
        if (spot == null) {
            owner.sendMessage(Text.literal("Practice bot: no room to spawn here (needs two free blocks above ground)"), false);
            wanted = false;
            return false;
        }
        MannequinEntity entity = EntityType.MANNEQUIN.create(world, SpawnReason.COMMAND);
        if (entity == null) {
            owner.sendMessage(Text.literal("Practice bot: this world does not allow mannequins"), false);
            wanted = false;
            return false;
        }
        entity.setComponent(DataComponentTypes.PROFILE, ProfileComponent.ofStatic(owner.getGameProfile()));
        entity.refreshPositionAndAngles(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, owner.getYaw() + 180f, 0f);
        entity.addCommandTag(TAG);
        entity.setCustomName(Text.literal("Practice Bot"));
        entity.setCustomNameVisible(true);
        equip(entity, WingConfig.botKit);
        bot = entity;
        if (!world.spawnEntity(entity)) {
            owner.sendMessage(Text.literal("Practice bot: the world refused the spawn"), false);
            bot = null;
            wanted = false;
            return false;
        }
        anchor = spot;
        path = List.of();
        repathIn = 0;
        patrolLeg = 0;
        stuckTicks = 0;
        owner.sendMessage(Text.literal("Practice bot ready: " + MODES.get(WingConfig.botMode)), true);
        return true;
    }

    private static void equip(MannequinEntity e, int kit) {
        Item[][] kits = {
                {Items.IRON_SWORD, Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS},
                {Items.DIAMOND_SWORD, Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS},
                {Items.NETHERITE_SWORD, Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS}};
        if (kit < 1 || kit > kits.length) {
            return;
        }
        EquipmentSlot[] slots = {EquipmentSlot.MAINHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (int i = 0; i < slots.length; i++) {
            e.equipStack(slots[i], new ItemStack(kits[kit - 1][i]));
        }
    }

    private static void tick(MinecraftServer server) {
        if (!leftovers.isEmpty()) {
            leftovers.forEach(Entity::discard);
            leftovers.clear();
        }
        if (!wanted) {
            return;
        }
        if (server.isRemote()) {
            clear();
            return;
        }
        ServerPlayerEntity owner = server.getPlayerManager().getPlayer(ownerId);
        if (owner == null) {
            clear();
            return;
        }
        if (!owner.isAlive()) {
            return;
        }
        if (bot != null && !bot.isRemoved() && bot.getEntityWorld() != owner.getEntityWorld()) {
            discard(); // you changed dimension: the bot follows you there
            respawnIn = 20;
            return;
        }
        if (bot == null || bot.isRemoved() || !bot.isAlive()) {
            if (respawnIn == 0) {
                if (bot != null && !WingConfig.botRespawn) {
                    clear();
                    return;
                }
                respawnIn = 40;
            } else if (--respawnIn == 0) {
                discard();
                spawn(owner);
            }
            return;
        }
        drive(owner, (ServerWorld) bot.getEntityWorld());
    }

    // ---------------------------------------------------------------- movement

    private static void drive(ServerPlayerEntity owner, ServerWorld world) {
        double dx = owner.getX() - bot.getX();
        double dz = owner.getZ() - bot.getZ();
        double toOwner = Math.sqrt(dx * dx + dz * dz);
        int mode = WingConfig.botMode;
        double speed = WALK * WingConfig.botSpeedPct / 100.0;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        WorldGrid grid = new WorldGrid(world);

        double mx = 0;
        double mz = 0;
        boolean jump = false;
        float face = yawTo(dx, dz);

        if (mode == FOLLOW) {
            if (toOwner > 32 || Math.abs(owner.getY() - bot.getY()) > 16) {
                BlockPos spot = standableNear(grid, owner.getBlockPos());
                if (spot != null) {
                    bot.requestTeleport(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
                    path = List.of();
                }
            } else if (toOwner > 2.5) {
                if (--repathIn <= 0) {
                    repath(grid, owner.getBlockPos());
                    repathIn = 10;
                }
                double[] m = followPath(speed);
                if (m != null) {
                    mx = m[0];
                    mz = m[1];
                    jump = m[2] > 0;
                    face = yawTo(mx, mz);
                }
            }
        } else if (mode == PATROL) {
            if (pathIndex >= path.size() || --repathIn <= 0) {
                int[][] corners = {{5, 5}, {5, -5}, {-5, -5}, {-5, 5}};
                int[] c = corners[patrolLeg % 4];
                BlockPos goal = anchor.add(c[0], 0, c[1]);
                if (bot.getBlockPos().getSquaredDistance(goal) < 3 || (pathIndex >= path.size() && !path.isEmpty())) {
                    patrolLeg++;
                    c = corners[patrolLeg % 4];
                    goal = anchor.add(c[0], 0, c[1]);
                }
                repath(grid, goal);
                repathIn = 40;
                if (path.isEmpty()) {
                    patrolLeg++;
                }
            }
            double[] m = followPath(speed);
            if (m != null) {
                mx = m[0];
                mz = m[1];
                jump = m[2] > 0;
                face = yawTo(mx, mz);
            }
        } else if (mode == STRAFE && toOwner > 0.1 && toOwner < 24) {
            if (--strafeIn <= 0) {
                strafeDir = r.nextBoolean() ? 1 : -1;
                strafeIn = r.nextInt(8, 28);
            }
            double ux = dx / toOwner;
            double uz = dz / toOwner;
            double radial = toOwner > 3.8 ? 0.7 : toOwner < 2.4 ? -0.7 : 0.0;
            double sx = -uz * strafeDir + ux * radial;
            double sz = ux * strafeDir + uz * radial;
            double len = Math.sqrt(sx * sx + sz * sz);
            mx = sx / len * speed;
            mz = sz / len * speed;
            // never walk off a ledge or into a wall: turn round instead
            BlockPos ahead = BlockPos.ofFloored(bot.getX() + mx * 4, bot.getY() + 0.01, bot.getZ() + mz * 4);
            if (!grid.standable(ahead.getX(), ahead.getY(), ahead.getZ())
                    && !grid.standable(ahead.getX(), ahead.getY() - 1, ahead.getZ())) {
                strafeDir = -strafeDir;
                mx = 0;
                mz = 0;
            }
        } else if (mode == JUMP) {
            jump = true;
        }

        if (WingConfig.botRandomJumps && r.nextInt(30) == 0) {
            jump = true;
        }
        boolean moving = mx != 0 || mz != 0;
        if (moving && bot.horizontalCollision) {
            jump = true;
        }
        stuckTicks = moving && bot.getEntityPos().squaredDistanceTo(lastPos) < 0.0004 ? stuckTicks + 1 : 0;
        lastPos = bot.getEntityPos();
        if (stuckTicks > 20) {
            stuckTicks = 0;
            repathIn = 0;
            jump = true;
        }

        // leave knockback alone while the bot is reacting to a hit
        if (bot.hurtTime == 0) {
            Vec3d v = bot.getVelocity();
            double vy = jump && bot.isOnGround() ? JUMP_VELOCITY : v.y;
            bot.setVelocity(mx, vy, mz);
        }
        bot.setYaw(face);
        bot.setHeadYaw(face);
        bot.setBodyYaw(face);
    }

    private static void repath(PathFinder.Grid grid, BlockPos goal) {
        BlockPos from = standableNear(grid, bot.getBlockPos());
        BlockPos to = standableNear(grid, goal);
        if (from == null || to == null) {
            return; // in mid-air, or nowhere to go: keep the old path
        }
        path = PathFinder.find(grid, new PathFinder.Node(from.getX(), from.getY(), from.getZ()),
                new PathFinder.Node(to.getX(), to.getY(), to.getZ()), 800);
        pathIndex = 0;
    }

    /** {vx, vz, jump?1:0} towards the next node, or null at the end of the path. */
    private static double[] followPath(double speed) {
        while (pathIndex < path.size()) {
            PathFinder.Node n = path.get(pathIndex);
            double dx = n.x() + 0.5 - bot.getX();
            double dz = n.z() + 0.5 - bot.getZ();
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d < 0.35 && Math.abs(n.y() - bot.getY()) < 1.0) {
                pathIndex++;
                continue;
            }
            if (d < 0.001) {
                return null;
            }
            double s = Math.min(speed, d);
            return new double[]{dx / d * s, dz / d * s, n.y() > bot.getY() + 0.6 ? 1 : 0};
        }
        return null;
    }

    private static float yawTo(double dx, double dz) {
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }

    /** The closest block to {@code p} where something two blocks tall can stand, or null. */
    private static BlockPos standableNear(PathFinder.Grid grid, BlockPos p) {
        for (int radius = 0; radius <= 3; radius++) {
            for (int dy : new int[]{0, -1, 1, -2, 2, -3}) {
                for (int dx = -radius; dx <= radius; dx++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) == radius
                                && grid.standable(p.getX() + dx, p.getY() + dy, p.getZ() + dz)) {
                            return p.add(dx, dy, dz);
                        }
                    }
                }
            }
        }
        return null;
    }

    private record WorldGrid(ServerWorld world) implements PathFinder.Grid {
        @Override
        public boolean standable(int x, int y, int z) {
            BlockPos floor = new BlockPos(x, y - 1, z);
            BlockState below = world.getBlockState(floor);
            return !below.getCollisionShape(world, floor).isEmpty() && clear(x, y, z) && clear(x, y + 1, z);
        }

        @Override
        public boolean clear(int x, int y, int z) {
            BlockPos pos = new BlockPos(x, y, z);
            return world.getBlockState(pos).getCollisionShape(world, pos).isEmpty()
                    && !world.getFluidState(pos).isIn(FluidTags.LAVA);
        }
    }
}

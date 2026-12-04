package com.tempestwings;

import net.minecraft.util.Identifier;

/** Every wing set: shape, particles, and textures (textures/wings/&lt;id&gt;.png and &lt;id&gt;_circle.png). */
public enum WingStyle {
    VOID("void", "Void", 0xB45CFF, Family.FEATHERS, 0.62f,
            TempestParticles.Sprite.MOTE, 0xB45CFF, 0.35f, TempestParticles.Sprite.GLOW, 0x6A2CFF, 0.10f),
    STORM("storm", "Storm", 0x8FB0FF, Family.FEATHERS, 0.50f,
            TempestParticles.Sprite.SPARK, 0xA9C4FF, 0.30f, null, 0, 0f),
    NATURE("nature", "Nature", 0x5CF0A8, Family.FEATHERS, 0.55f,
            TempestParticles.Sprite.PETAL, 0x5CF0A8, 0.14f, null, 0, 0f),
    FROST("frost", "Frost", 0xB4E6FF, Family.FEATHERS, 0.55f,
            TempestParticles.Sprite.SNOW, 0xD6F2FF, 0.35f, null, 0, 0f),
    FLAME("flame", "Flame", 0xFF9A1E, Family.FEATHERS, 0.60f,
            TempestParticles.Sprite.FLAME, 0xFF9A1E, 0.40f, TempestParticles.Sprite.SMOKE, 0x4A4440, 0.05f),
    DEVIL("devil", "Devil", 0xFF3A1E, Family.MEMBRANE, 0.50f,
            TempestParticles.Sprite.FLAME, 0xFF3A1E, 0.18f, TempestParticles.Sprite.MOTE, 0xE3263A, 0.28f),
    DRAGON("dragon", "Dragon", 0x4EE07A, Family.MEMBRANE, 0f,
            TempestParticles.Sprite.MOTE, 0x4EE07A, 0.30f, TempestParticles.Sprite.SMOKE, 0x46524A, 0.06f),
    ENDER("ender", "Ender Dragon", 0xD04CFF, Family.MEMBRANE, 0.50f,
            TempestParticles.Sprite.MOTE, 0xD04CFF, 0.45f, TempestParticles.Sprite.RUNE, 0x9A4CFF, 0.12f),
    WITHER("wither", "Wither", 0x7AD8FF, Family.MEMBRANE, 0f,
            TempestParticles.Sprite.FLAME, 0x7AD8FF, 0.25f, TempestParticles.Sprite.SMOKE, 0x333C44, 0.08f),
    ANGEL("angel", "Angel", 0xFFE08A, Family.FEATHERS, 0.65f,
            TempestParticles.Sprite.FEATHER, 0xFFF3C4, 0.10f, TempestParticles.Sprite.SPARK, 0xFFE08A, 0.18f),
    PHOENIX("phoenix", "Phoenix", 0xFF6A1E, Family.FEATHERS, 0.60f,
            TempestParticles.Sprite.FLAME, 0xFF6A1E, 0.35f, TempestParticles.Sprite.SPARK, 0xFFD166, 0.10f),
    CRYSTAL("crystal", "Crystal", 0x7AE6F5, Family.FEATHERS, 0.55f,
            TempestParticles.Sprite.SPARK, 0x7AE6F5, 0.25f, TempestParticles.Sprite.RUNE, 0xB8F6FF, 0.10f),
    GALAXY("galaxy", "Galaxy", 0x7A6CFF, Family.FEATHERS, 0.60f,
            TempestParticles.Sprite.SPARK, 0x9C90FF, 0.25f, TempestParticles.Sprite.GLOW, 0xFF7AD9, 0.10f),
    FAIRY("fairy", "Fairy", 0xFF9AE6, Family.INSECT, 0.55f,
            TempestParticles.Sprite.PETAL, 0xFF9AE6, 0.15f, TempestParticles.Sprite.SPARK, 0xFFE1F7, 0.14f);

    /** Only used for the label in the settings screen. */
    public enum Family {
        FEATHERS("Feathered wings"), MEMBRANE("Bone and skin wings"), INSECT("Insect wings");

        public final String label;

        Family(String label) {
            this.label = label;
        }
    }

    /** The glow / burst sprite behind the back during the reveal (tinted with the accent colour). */
    public static final Identifier AURA_TEXTURE = Identifier.of(TempestWingsClient.MOD_ID, "textures/wings/aura.png");

    public final String id;
    public final String displayName;
    /** 0xRRGGBB colour used for highlights in the settings screen. */
    public final int accent;
    public final Family family;
    /** The wing rig (feathers, or bones + skin, or a flat strip). */
    public final WingModel model;
    /** Size of the smaller lower pair relative to the main pair; 0 = this style has no second pair. */
    public final float lowerScale;
    public final TempestParticles.Sprite particle;
    public final int particleColor;
    /** Chance per wing per tick of spawning one particle (scaled by how open the wing is). */
    public final float particleChance;
    public final TempestParticles.Sprite particle2;
    public final int particle2Color;
    public final float particleChance2;
    /** Feather / skin / strip texture (textures/wings/&lt;id&gt;.png). */
    public final Identifier wingTexture;
    /** Bone texture of membrane wings (textures/wings/&lt;id&gt;_arm.png). */
    public final Identifier armTexture;
    /** Rendered thumbnail for the settings screen (textures/wings/&lt;id&gt;_icon.png). */
    public final Identifier iconTexture;
    public final Identifier ringTexture;

    WingStyle(String id, String displayName, int accent, Family family, float lowerScale,
              TempestParticles.Sprite particle, int particleColor, float particleChance,
              TempestParticles.Sprite particle2, int particle2Color, float particleChance2) {
        this.id = id;
        this.displayName = displayName;
        this.accent = accent;
        this.family = family;
        this.model = WingModels.get(id);
        this.lowerScale = lowerScale;
        this.particle = particle;
        this.particleColor = particleColor;
        this.particleChance = particleChance;
        this.particle2 = particle2;
        this.particle2Color = particle2Color;
        this.particleChance2 = particleChance2;
        this.wingTexture = Identifier.of(TempestWingsClient.MOD_ID, "textures/wings/" + id + ".png");
        this.armTexture = Identifier.of(TempestWingsClient.MOD_ID, "textures/wings/" + id + "_arm.png");
        this.iconTexture = Identifier.of(TempestWingsClient.MOD_ID, "textures/wings/" + id + "_icon.png");
        this.ringTexture = Identifier.of(TempestWingsClient.MOD_ID, "textures/wings/" + id + "_circle.png");
    }

    public WingStyle next() {
        WingStyle[] all = values();
        return all[(ordinal() + 1) % all.length];
    }

    public static WingStyle byId(String id) {
        for (WingStyle style : values()) {
            if (style.id.equalsIgnoreCase(id)) {
                return style;
            }
        }
        return VOID;
    }
}

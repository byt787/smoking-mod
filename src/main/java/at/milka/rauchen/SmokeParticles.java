package at.milka.rauchen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * Eigene Partikel. Sie werden direkt erzeugt statt als Partikel-Typ registriert,
 * damit die Registries mit denen des Servers übereinstimmen.
 */
final class SmokeParticles {
    private SmokeParticles() {}

    private static TextureAtlasSprite sprite(String name) {
        return Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES)
            .getSprite(Identifier.fromNamespaceAndPath(RauchenClient.ID, name));
    }

    private static void add(SingleQuadParticle particle, int rgb) {
        particle.setColor((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f);
        Minecraft.getInstance().particleEngine.add(particle);
    }

    /** Rauchwolke, die beim Aufsteigen größer und durchsichtiger wird. */
    static void puff(ClientLevel level, Vec3 pos, Vec3 speed, float size, int lifetime, float alpha, int rgb) {
        add(new Puff(level, pos, speed, size, lifetime, alpha, sprite("rauch_" + level.getRandom().nextInt(4))), rgb);
    }

    static void ring(ClientLevel level, Vec3 pos, Vec3 speed, Quaternionf rotation, float size, int rgb) {
        add(new Ring(level, pos, speed, rotation, size, sprite("ring")), rgb);
    }

    static void ash(ClientLevel level, Vec3 pos) {
        var random = level.getRandom();
        Vec3 speed = new Vec3(random.nextGaussian() * 0.008, -0.01, random.nextGaussian() * 0.008);
        add(new Bit(level, pos, speed, 0.018f + random.nextFloat() * 0.014f, 50 + random.nextInt(30), 0.12f, false, sprite("asche")), 0xFFFFFF);
    }

    static void spark(ClientLevel level, Vec3 pos, double spread) {
        var random = level.getRandom();
        Vec3 speed = new Vec3(random.nextGaussian(), Math.abs(random.nextGaussian()), random.nextGaussian()).scale(spread);
        add(new Bit(level, pos, speed, 0.02f + random.nextFloat() * 0.015f, 10 + random.nextInt(14), 0.5f, true, sprite("funke")), 0xFFFFFF);
    }

    /** Seifenblase, die langsam aufsteigt und am Ende platzt. */
    static void bubble(ClientLevel level, Vec3 pos, Vec3 speed, float size, int rgb) {
        add(new Bubble(level, pos, speed, size, 60 + level.getRandom().nextInt(60), sprite("blase")), rgb);
    }

    static void sparkle(ClientLevel level, Vec3 pos, int rgb) {
        add(new Bit(level, pos, new Vec3(0, 0.01, 0), 0.05f, 30, -0.01f, true, sprite("glitzer")), rgb);
    }

    /** Kleines Aroma-Bildchen aus der Vape. */
    static void aroma(ClientLevel level, Vec3 pos, Vec3 speed, Look.Flavor flavor) {
        add(new Bit(level, pos, speed, 0.05f + level.getRandom().nextFloat() * 0.03f, 25 + level.getRandom().nextInt(20), 0.03f, false, sprite("aroma_" + flavor.ordinal())), 0xFFFFFF);
    }

    /** Krümel, Spritzer und Kaugummifetzen. */
    static void crumb(ClientLevel level, Vec3 pos, double spread, int rgb) {
        var random = level.getRandom();
        Vec3 speed = new Vec3(random.nextGaussian(), Math.abs(random.nextGaussian()), random.nextGaussian()).scale(spread);
        add(new Bit(level, pos, speed, 0.015f + random.nextFloat() * 0.015f, 14 + random.nextInt(14), 0.7f, false, sprite("kruemel")), rgb);
    }

    /** Tropfen, der im Bogen fällt. Einige hinterlassen eine kleine Pfütze. */
    static void drop(ClientLevel level, Vec3 pos, Vec3 speed, int rgb) {
        add(new Drop(level, pos, speed, rgb, sprite("kruemel")), rgb);
    }

    /** Schwebendes Herzchen aus Minecraft. */
    static void heart(ClientLevel level, Vec3 pos, Vec3 speed, float size, int lifetime) {
        TextureAtlasSprite sprite = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES).getSprite(Identifier.withDefaultNamespace("heart"));
        add(new Heart(level, pos, speed, size, lifetime, sprite), 0xFFFFFF);
    }

    private abstract static class Base extends SingleQuadParticle {
        Base(ClientLevel level, Vec3 pos, Vec3 speed, TextureAtlasSprite sprite) {
            super(level, pos.x, pos.y, pos.z, sprite);
            setParticleSpeed(speed.x, speed.y, speed.z);
            setSize(0.05f, 0.05f);
        }

        @Override
        protected Layer getLayer() {
            return Layer.TRANSLUCENT;
        }
    }

    private static final class Puff extends Base {
        private final float startSize, startAlpha, spin;

        Puff(ClientLevel level, Vec3 pos, Vec3 speed, float size, int lifetime, float alpha, TextureAtlasSprite sprite) {
            super(level, pos, speed, sprite);
            startSize = size;
            startAlpha = alpha;
            this.lifetime = lifetime;
            this.alpha = alpha * 0.5f;
            gravity = -0.012f;
            friction = 0.93f;
            roll = oRoll = random.nextInt(4) * Mth.HALF_PI;
            spin = (random.nextFloat() - 0.5f) * 0.03f;
        }

        @Override
        public void tick() {
            super.tick();
            oRoll = roll;
            roll += spin;
            xd += random.nextGaussian() * 0.0006;
            zd += random.nextGaussian() * 0.0006;
            float t = age / (float) lifetime;
            alpha = startAlpha * Math.min(1f, 0.5f + age / 6f) * (1f - t * t);
        }

        @Override
        public float getQuadSize(float partialTick) {
            float t = (age + partialTick) / lifetime;
            return startSize * (0.5f + 1.9f * (float) Math.sqrt(t));
        }
    }

    /** Rauchring mit fester Ausrichtung, von beiden Seiten sichtbar. */
    private static final class Ring extends Base {
        private final float startSize;
        private final Quaternionf front, back;

        Ring(ClientLevel level, Vec3 pos, Vec3 speed, Quaternionf rotation, float size, TextureAtlasSprite sprite) {
            super(level, pos, speed, sprite);
            startSize = size;
            front = new Quaternionf(rotation);
            back = new Quaternionf(rotation).rotateY(Mth.PI);
            lifetime = 70;
            alpha = 0.9f;
            friction = 0.985f;
        }

        @Override
        public void tick() {
            super.tick();
            float t = age / (float) lifetime;
            alpha = 0.9f * (1f - t * t);
        }

        @Override
        public void extract(QuadParticleRenderState state, Camera camera, float partialTick) {
            extractRotatedQuad(state, camera, front, partialTick);
            extractRotatedQuad(state, camera, back, partialTick);
        }

        @Override
        public float getQuadSize(float partialTick) {
            float t = (age + partialTick) / lifetime;
            // Der Ring weitet sich und wabert dabei ein wenig.
            return startSize * (0.35f + 1.9f * (float) Math.sqrt(t)) * (1f + 0.04f * Mth.sin((age + partialTick) * 0.5f));
        }
    }

    private static final class Bubble extends Base {
        private final float phase;

        Bubble(ClientLevel level, Vec3 pos, Vec3 speed, float size, int lifetime, TextureAtlasSprite sprite) {
            super(level, pos, speed, sprite);
            quadSize = size;
            this.lifetime = lifetime;
            gravity = -0.008f;
            friction = 0.94f;
            phase = random.nextFloat() * Mth.TWO_PI;
        }

        @Override
        public void tick() {
            super.tick();
            xd += Mth.sin(age * 0.17f + phase) * 0.0012;
            zd += Mth.cos(age * 0.13f + phase) * 0.0012;
        }

        @Override
        public float getQuadSize(float partialTick) {
            float t = age + partialTick;
            float pop = Math.max(0f, t - lifetime + 2f) * 0.35f;
            return quadSize * (Math.min(1f, 0.3f + t / 6f) + pop) * (1f + 0.05f * Mth.sin(t * 0.4f + phase));
        }
    }

    private static final class Heart extends Base {
        private final float size;

        Heart(ClientLevel level, Vec3 pos, Vec3 speed, float size, int lifetime, TextureAtlasSprite sprite) {
            super(level, pos, speed, sprite);
            this.size = size;
            this.lifetime = lifetime;
            quadSize = 0f;
            friction = 0.97f;
        }

        @Override
        public void tick() {
            super.tick();
            // Ploppt auf und schlägt ein bisschen.
            quadSize = size * Math.min(1f, age / 4f) * (1f + 0.12f * Mth.sin(age * 0.5f));
            alpha = Math.min(1f, (lifetime - age) / 8f);
        }
    }

    private static final class Drop extends Base {
        private final int rgb;

        Drop(ClientLevel level, Vec3 pos, Vec3 speed, int rgb, TextureAtlasSprite sprite) {
            super(level, pos, speed, sprite);
            this.rgb = rgb;
            quadSize = 0.028f;
            lifetime = 60;
            gravity = 0.9f;
            friction = 0.99f;
            alpha = 0.85f;
        }

        @Override
        public void tick() {
            super.tick();
            boolean fire = level.getBlockState(BlockPos.containing(x, y, z)).is(BlockTags.FIRE);
            if (!onGround && !fire) return;
            remove();
            Vec3 pos = new Vec3(x, y, z);
            if (fire) {
                puff(level, pos, new Vec3(0, 0.05, 0), 0.08f, 30, 0.6f, 0xE8E8E8);
                if (random.nextInt(12) == 0) level.playLocalSound(x, y, z, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.3f, 1.6f, false);
            } else if (random.nextInt(3) == 0) {
                crumb(level, pos.add(0, 0.03, 0), 0.03, rgb);
            } else if (random.nextInt(5) == 0) {
                add(new Puddle(level, pos.add(0, 0.012 + random.nextFloat() * 0.01, 0), sprite), rgb);
            }
        }
    }

    /** Liegt flach auf dem Boden und trocknet langsam weg. */
    private static final class Puddle extends Base {
        private static final Quaternionf FLAT = new Quaternionf().rotationX(-Mth.HALF_PI);

        Puddle(ClientLevel level, Vec3 pos, TextureAtlasSprite sprite) {
            super(level, pos, Vec3.ZERO, sprite);
            lifetime = 260;
            gravity = 0f;
            quadSize = 0.07f + random.nextFloat() * 0.08f;
        }

        @Override
        public void tick() {
            super.tick();
            alpha = 0.6f * Math.min(1f, (lifetime - age) / 80f);
        }

        @Override
        public void extract(QuadParticleRenderState state, Camera camera, float partialTick) {
            extractRotatedQuad(state, camera, FLAT, partialTick);
        }

        @Override
        public float getQuadSize(float partialTick) {
            return quadSize * Math.min(1f, (age + partialTick) / 12f);
        }
    }

    /** Ascheflocke oder Funke. */
    private static final class Bit extends Base {
        private final boolean glowing;

        Bit(ClientLevel level, Vec3 pos, Vec3 speed, float size, int lifetime, float gravity, boolean glowing, TextureAtlasSprite sprite) {
            super(level, pos, speed, sprite);
            quadSize = size;
            this.lifetime = lifetime;
            this.gravity = gravity;
            this.glowing = glowing;
            friction = 0.96f;
            roll = oRoll = random.nextFloat() * Mth.TWO_PI;
        }

        @Override
        public void tick() {
            super.tick();
            oRoll = roll;
            if (!onGround) roll += 0.12f;
            alpha = Math.min(1f, (lifetime - age) / 8f);
        }

        @Override
        protected int getLightCoords(float partialTick) {
            return glowing ? 0xF000F0 : super.getLightCoords(partialTick);
        }
    }
}

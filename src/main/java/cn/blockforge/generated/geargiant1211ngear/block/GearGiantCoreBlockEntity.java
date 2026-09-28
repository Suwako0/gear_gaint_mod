package cn.blockforge.generated.geargiant1211ngear.block;

import cn.blockforge.generated.geargiant1211ngear.GeneratedMod;
import cn.blockforge.generated.geargiant1211ngear.entity.GearGiantEntity;
import cn.blockforge.generated.geargiant1211ngear.registry.ModBlocks;
import cn.blockforge.generated.geargiant1211ngear.registry.ModEntities;
import cn.blockforge.generated.geargiant1211ngear.util.AnnounceUtil;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * 齿轮巨人核心的 Create 6 动力方块实体。
 *
 * <p>核心本身是标准 {@link KineticBlockEntity}：Create 负责轴连接、转速传播和应力网络。
 * 只有真实接入的网络以至少 {@link #MIN_ROTATION_RPM} RPM 运行，且网络未过载（此时
 * {@link #getSpeed()} 才会返回非零），核心才会累计召唤能量。</p>
 */
public class GearGiantCoreBlockEntity extends KineticBlockEntity {
    /** 需要达到的最低实际转速（RPM）。 */
    public static final float MIN_ROTATION_RPM = 16.0F;
    public static final int CHARGE_TOTAL = 200;
    public static final int SUMMON_COOLDOWN = 2400;
    /** 召唤后核心过载爆碎的倒计时（刻），给玩家留出先看清巨人的时间。 */
    public static final int SHATTER_DELAY = 45;
    private static final ResourceLocation ACTIVATION_ADVANCEMENT =
            ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "gear_giant/placed_core");

    private int charge;
    private int cooldown;
    private int explodeTimer;
    /** 巨人存在性检查的节流计数与缓存结果：避免每刻都在 96 格范围内做实体查询。 */
    private int bossCheckTimer;
    private boolean bossNearbyCached;
    private boolean lastCharging;
    /** 放置核心的玩家；只有这名玩家在首次以有效 Create 动力激活核心时获得进度。 */
    private UUID activator;

    public GearGiantCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModEntities.GEAR_CORE.get(), pos, state);
    }

    @Override
    public void tick() {
        super.tick();
        // 思索（Ponder）等虚拟世界也可能 tick 到本实体：那里没有真实服务端，
        // 绝不能跑充能/召唤/实体查询，否则虚拟世界会被拖垮。
        if (this.level instanceof ServerLevel serverLevel && serverLevel.getServer() != null) {
            this.serverTick(serverLevel);
        }
    }

    private void serverTick(ServerLevel level) {
        BlockPos pos = this.worldPosition;
        BlockState state = this.getBlockState();
        if (!state.is(ModBlocks.GEAR_GIANT_CORE.get())) {
            return;
        }
        if (this.explodeTimer > 0) {
            this.explodeTimer--;
            this.shatterWarning(level, pos);
            if (this.explodeTimer == 0) {
                this.detonate(level, pos);
            }
            return;
        }
        if (this.cooldown > 0) {
            this.cooldown--;
            if (this.charge > 0) {
                this.charge = 0;
                this.syncCharging(level, pos, state, false);
            }
            return;
        }

        // getSpeed() 是 Create 的实际可用转速：网络应力过载时 Create 会返回 0，
        // 因而不会把“看似连接但动力不足”的网络误判成有效输入。
        float speed = Math.abs(this.getSpeed());
        boolean spinning = speed >= MIN_ROTATION_RPM;
        if (this.bossCheckTimer-- <= 0) {
            this.bossCheckTimer = 20;
            this.bossNearbyCached = bossNearby(level, pos);
        }
        if (spinning) {
            // 同一区域已有巨人时不启动新的召唤，保持待命并清除残留的充能显示。
            if (this.bossNearbyCached) {
                if (this.charge > 0) {
                    this.charge = 0;
                    this.syncCharging(level, pos, state, false);
                }
                return;
            }
            if (this.charge == 0) {
                this.awardActivation(level);
            }
            this.charge = Math.min(CHARGE_TOTAL, this.charge + 1);
            this.syncCharging(level, pos, state, true);
            this.chargeFx(level, pos);
            if (this.charge >= CHARGE_TOTAL) {
                this.summon(level, pos);
                this.charge = 0;
                this.cooldown = SUMMON_COOLDOWN;
                this.syncCharging(level, pos, state, false);
            }
        } else if (this.charge > 0) {
            this.charge = Math.max(0, this.charge - 2);
            if (this.charge == 0) {
                this.syncCharging(level, pos, state, false);
            }
        }
    }

    /** 由核心方块在放置时写入，以确保进度只能通过真实动力激活获得。 */
    public void setActivator(UUID activator) {
        this.activator = activator;
        this.setChanged();
    }

    private void awardActivation(ServerLevel level) {
        if (this.activator == null) {
            return;
        }
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(this.activator);
        AdvancementHolder advancement = level.getServer().getAdvancements().get(ACTIVATION_ADVANCEMENT);
        if (player != null && advancement != null) {
            player.getAdvancements().award(advancement, "activated");
        }
    }

    private static boolean bossNearby(ServerLevel level, BlockPos pos) {
        return !level.getEntitiesOfClass(GearGiantEntity.class, new AABB(pos).inflate(96.0)).isEmpty();
    }

    private void chargeFx(ServerLevel level, BlockPos pos) {
        if (this.charge % 8 == 0) {
            Vec3 center = Vec3.atCenterOf(pos).add(0.0, 0.9, 0.0);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    center.x, center.y, center.z, 2, 0.45, 0.25, 0.45, 0.0);
        }
        if (this.charge % 24 == 0) {
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.7F,
                    0.8F + (this.charge / (float) CHARGE_TOTAL) * 0.8F);
        }
    }

    private void summon(ServerLevel level, BlockPos pos) {
        BlockPos spawnPos = pos.above(2);
        while (spawnPos.getY() < level.getMaxBuildHeight() - 4 && !level.isEmptyBlock(spawnPos)) {
            spawnPos = spawnPos.above();
        }
        GearGiantEntity giant = ModEntities.GEAR_GIANT.get().create(level);
        if (giant == null) {
            return;
        }
        giant.setPos(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5);
        level.addFreshEntity(giant);

        level.playSound(null, pos, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.6F, 0.7F);
        level.sendParticles(ParticleTypes.PORTAL,
                pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 40, 0.7, 0.7, 0.7, 0.05);
        AnnounceUtil.broadcastTitle(level, Vec3.atCenterOf(pos), 96.0,
                Component.translatable("gear_giant.summon.title"),
                Component.translatable("gear_giant.summon.subtitle"),
                Component.translatable("gear_giant.summon.chat"));

        // 核心已完成使命：短暂过载后爆碎消失（纯声光，不破坏地形、不伤人）。
        this.explodeTimer = SHATTER_DELAY;
        this.setChanged();
    }

    /** 爆碎前的过载抖动：闪烁火花 + 越来越急的金属声。 */
    private void shatterWarning(ServerLevel level, BlockPos pos) {
        if (this.explodeTimer % 6 == 0) {
            Vec3 center = Vec3.atCenterOf(pos);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    center.x, center.y, center.z, 6, 0.5, 0.5, 0.5, 0.28);
            float f = 1.0F - this.explodeTimer / (float) SHATTER_DELAY;
            level.playSound(null, pos, SoundEvents.METAL_PRESSURE_PLATE_CLICK_ON,
                    SoundSource.BLOCKS, 0.8F, 0.8F + f * 1.4F);
        }
    }

    /** 过载爆碎：一次性声光 + 碎块粒子，只移除核心本身，周边地形毫发无损。 */
    private void detonate(ServerLevel level, BlockPos pos) {
        Vec3 center = Vec3.atCenterOf(pos).add(0.0, 0.35, 0.0);
        level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE.value(),
                SoundSource.BLOCKS, 1.5F, 0.6F);
        level.playSound(null, pos, SoundEvents.ANVIL_BREAK, SoundSource.BLOCKS, 1.4F, 0.8F);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER,
                center.x, center.y, center.z, 2, 0.0, 0.0, 0.0, 0.0);
        level.sendParticles(ParticleTypes.LARGE_SMOKE,
                center.x, center.y, center.z, 45, 0.7, 0.6, 0.7, 0.09);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                center.x, center.y, center.z, 70, 0.85, 0.7, 0.85, 0.4);
        level.sendParticles(ParticleTypes.POOF,
                center.x, center.y, center.z, 20, 0.5, 0.45, 0.5, 0.12);
        BlockState self = level.getBlockState(pos);
        if (self.is(ModBlocks.GEAR_GIANT_CORE.get())) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, self),
                    center.x, center.y, center.z, 40, 0.45, 0.4, 0.45, 0.16);
        }
        AnnounceUtil.actionBar(level, Vec3.atCenterOf(pos), 64.0,
                Component.translatable("gear_giant.core.shattered"));
        level.destroyBlock(pos, false, null);
    }

    private void syncCharging(ServerLevel level, BlockPos pos, BlockState state, boolean charging) {
        if (this.lastCharging != charging) {
            this.lastCharging = charging;
            level.setBlock(pos, state.setValue(GearGiantCoreBlock.CHARGING, charging), 2);
            this.setChanged();
        }
    }

    public float chargeProgress() {
        return this.charge / (float) CHARGE_TOTAL;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("gg_charge", this.charge);
        tag.putInt("gg_cooldown", this.cooldown);
        tag.putInt("gg_explode", this.explodeTimer);
        if (this.activator != null) {
            tag.putUUID("gg_activator", this.activator);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        this.charge = tag.getInt("gg_charge");
        this.cooldown = tag.getInt("gg_cooldown");
        this.explodeTimer = tag.getInt("gg_explode");
        this.activator = tag.hasUUID("gg_activator") ? tag.getUUID("gg_activator") : null;
    }
}

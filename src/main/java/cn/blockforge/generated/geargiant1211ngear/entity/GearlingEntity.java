package cn.blockforge.generated.geargiant1211ngear.entity;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** 齿轮仆从：第二阶段由巨人放出，替它缠住玩家。 */
public class GearlingEntity extends Monster {

    public GearlingEntity(EntityType<? extends GearlingEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 64.0)
                .add(Attributes.ARMOR, 6.0)
                .add(Attributes.MOVEMENT_SPEED, 0.37)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.1, true));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    private static final EntityDataAccessor<Integer> OWNER =
            SynchedEntityData.defineId(GearlingEntity.class, EntityDataSerializers.INT);
    private UUID owner;
    private int missingTicks;

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(OWNER, -1);
    }

    public void bind(GearGiantEntity giant) {
        owner = giant.getUUID();
        entityData.set(OWNER, giant.getId());
    }

    public boolean belongsTo(GearGiantEntity giant) {
        return giant.getUUID().equals(owner);
    }

    public GearGiantEntity linkedGiant() {
        return level().getEntity(entityData.get(OWNER)) instanceof GearGiantEntity giant
                && giant.isShieldActive() && distanceToSqr(giant) <= 48 * 48 ? giant : null;
    }

    @Override
    public void tick() {
        super.tick();
        if (owner == null || !(level() instanceof ServerLevel server) || tickCount % 10 != 0) return;
        if (server.getEntity(owner) instanceof GearGiantEntity giant) {
            missingTicks = 0;
            if (!giant.isAlive() || giant.getGiantPhase() == 3) discard();
            else bind(giant);
        } else if ((missingTicks += 10) >= 200) {
            discard();
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (owner != null) tag.putUUID("GgOwner", owner);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        owner = tag.hasUUID("GgOwner") ? tag.getUUID("GgOwner") : null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.METAL_PRESSURE_PLATE_CLICK_ON;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ANVIL_BREAK;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(SoundEvents.METAL_PRESSURE_PLATE_CLICK_OFF, 0.4F, 1.6F);
    }

    @Override
    public SoundSource getSoundSource() {
        return SoundSource.HOSTILE;
    }
}

package cn.blockforge.generated.geargiant1211ngear.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Straight cast. Cover, sidestepping and a raised shield can all stop a hook. */
public class HookClawEntity extends ThrowableProjectile {
    private static final EntityDataAccessor<Boolean> LATCHED =
            SynchedEntityData.defineId(HookClawEntity.class, EntityDataSerializers.BOOLEAN);
    private Player victim;
    private float damage;
    private int reelTicks;
    private boolean expired;

    public HookClawEntity(EntityType<? extends HookClawEntity> type, Level level) {
        super(type, level);
    }

    public HookClawEntity(EntityType<? extends HookClawEntity> type, LivingEntity owner, Level level) {
        super(type, owner, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(LATCHED, false);
    }

    public void setHookDamage(float damage) { this.damage = damage; }
    public boolean isLatched() { return entityData.get(LATCHED); }
    @Override protected double getDefaultGravity() { return 0; }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return !isLatched() && entity instanceof Player p && !p.isCreative() && !p.isSpectator()
                && super.canHitEntity(entity);
    }

    @Override
    protected void onHit(HitResult hit) {
        if (level().isClientSide || isLatched()) return;
        if (!(getOwner() instanceof GearGiantEntity boss) || !(hit instanceof EntityHitResult result)
                || !(result.getEntity() instanceof Player player) || !boss.hasLineOfSight(player)
                || (damage > 0 && !player.hurt(damageSources().mobProjectile(this, boss), damage))) {
            discard();
            return;
        }
        victim = player;
        entityData.set(LATCHED, true);
        boss.setReeling(true);
        setDeltaMovement(Vec3.ZERO);
        player.displayClientMessage(Component.translatable("gear_giant.hook.caught"), true);
        playSound(SoundEvents.CHAIN_FALL, 1.2F, 0.8F);
    }

    @Override
    public void tick() {
        if (isLatched()) setDeltaMovement(Vec3.ZERO);
        if (level().isClientSide) {
            super.tick();
            return;
        }
        if (expired || !(getOwner() instanceof GearGiantEntity boss) || !boss.canAttackNow()
                || boss.plan().move() != GearAttack.Move.HOOK || tickCount > 95
                || (!isLatched() && distanceToSqr(boss) > 65 * 65)) {
            discard();
            return;
        }
        super.tick();
        if (isRemoved() || !isLatched()) return;
        if (victim == null || !victim.isAlive() || victim.level() != level() || victim.isCreative()
                || victim.isSpectator() || !boss.hasLineOfSight(victim) || ++reelTicks > 48) {
            discard();
            return;
        }
        Vec3 chest = victim.position().add(0, 1, 0);
        Vec3 delta = boss.position().add(0, 1.4, 0).subtract(chest);
        setPos(chest.add(delta.normalize().scale(0.35)));
        if (delta.length() <= 3.1) {
            if (damage > 0) victim.hurt(damageSources().mobAttack(boss), damage * 0.8F);
            victim.setDeltaMovement(delta.normalize().scale(-0.65).add(0, 0.45, 0));
            playSound(SoundEvents.ANVIL_LAND, 1.2F, 0.7F);
            discard();
        } else {
            Vec3 pull = delta.normalize().scale(Math.min(0.9, 0.32 + reelTicks * 0.035));
            victim.setDeltaMovement(pull.x, Mth.clamp(pull.y, -0.3, 0.4), pull.z);
            victim.fallDistance = 0;
            if (reelTicks % 7 == 0) playSound(SoundEvents.CHAIN_FALL, 0.7F, 1.5F);
        }
        victim.hurtMarked = true;
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide && isLatched() && getOwner() instanceof GearGiantEntity boss) boss.setReeling(false);
        super.remove(reason);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        expired = true;
    }
}

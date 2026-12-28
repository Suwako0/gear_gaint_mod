package cn.blockforge.generated.geargiant1211ngear.entity;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** 齿轮弹幕：旋转着飞出的机械齿轮，独立三维模型由客户端渲染。 */
public class GearProjectileEntity extends ThrowableItemProjectile {
    private static final EntityDataAccessor<Boolean> OVERCHARGED =
            SynchedEntityData.defineId(GearProjectileEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_DAMAGE =
            SynchedEntityData.defineId(GearProjectileEntity.class, EntityDataSerializers.FLOAT);

    public GearProjectileEntity(EntityType<? extends GearProjectileEntity> type, Level level) {
        super(type, level);
    }

    public GearProjectileEntity(EntityType<? extends GearProjectileEntity> type, LivingEntity owner, Level level) {
        super(type, owner, level);
    }

    public GearProjectileEntity(EntityType<? extends GearProjectileEntity> type, double x, double y, double z, Level level) {
        super(type, x, y, z, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_DAMAGE, 5.0F);
        builder.define(OVERCHARGED, false);
    }

    /** 命中伤害（由发射方按 skillDamageScale 折算后写入，随实体数据同步）。 */
    public void setGearDamage(float damage) {
        this.entityData.set(DATA_DAMAGE, Math.max(0.0F, damage));
    }

    public void setOvercharged(boolean active) { entityData.set(OVERCHARGED, active); }
    public boolean isOvercharged() { return entityData.get(OVERCHARGED); }

    public float getGearDamage() {
        return this.entityData.get(DATA_DAMAGE);
    }

    @Override
    protected Item getDefaultItem() {
        Item cogwheel = BuiltInRegistries.ITEM.get(ResourceLocation.parse("create:cogwheel"));
        return cogwheel == null || cogwheel == Items.AIR ? Items.IRON_NUGGET : cogwheel;
    }

    @Override
    protected double getDefaultGravity() {
        return 0;
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return !(entity instanceof GearGiantEntity || entity instanceof GearlingEntity || entity instanceof GearProjectileEntity)
                && super.canHitEntity(entity);
    }

    @Override
    public void tick() {
        if (!level().isClientSide && (tickCount > 48 || getOwner() instanceof GearGiantEntity boss
                && (!boss.isAlive() || boss.isStaggered() || boss.isPhaseInvulnerable()))) {
            discard();
            return;
        }
        super.tick();
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!level().isClientSide) discard();
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        Entity target = result.getEntity();
        if (this.level().isClientSide || target == this.getOwner()) {
            return;
        }
        DamageSource source = this.getOwner() instanceof LivingEntity living
                ? this.damageSources().mobProjectile(this, living)
                : this.damageSources().thrown(this, this.getOwner());
        target.hurt(source, this.getGearDamage());
        this.playSound(SoundEvents.ANVIL_HIT, 0.7F, 1.5F);
    }
}

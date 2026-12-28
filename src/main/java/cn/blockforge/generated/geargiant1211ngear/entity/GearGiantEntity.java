package cn.blockforge.generated.geargiant1211ngear.entity;

import cn.blockforge.generated.geargiant1211ngear.GeneratedMod;
import cn.blockforge.generated.geargiant1211ngear.config.ModConfigs;
import cn.blockforge.generated.geargiant1211ngear.entity.goal.GearGiantCombatGoal;
import cn.blockforge.generated.geargiant1211ngear.registry.ModEntities;
import cn.blockforge.generated.geargiant1211ngear.util.AnnounceUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** 服务端控制转场、反击窗口及所属仆从，招式快照由渲染器和战斗目标共享。 */
public class GearGiantEntity extends Monster {
    private static final float OUTGOING_DAMAGE_SCALE = 0.8F;
    private static final int SERVANT_COUNT = 3;
    private static final EntityDataAccessor<Integer> PHASE =
            SynchedEntityData.defineId(GearGiantEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> STATUS =
            SynchedEntityData.defineId(GearGiantEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<CompoundTag> PLAN =
            SynchedEntityData.defineId(GearGiantEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<CompoundTag> RELAY =
            SynchedEntityData.defineId(GearGiantEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final int SHIFT = 1, EXPOSED = 2, SHIELD = 4, HEALING = 8, REELING = 16, STARTING = 32;

    private final ServerBossEvent bossEvent = new ServerBossEvent(
            Component.translatable("entity." + GeneratedMod.MOD_ID + ".gear_giant"),
            BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_10);

    private GearGiantCombatGoal combatGoal;
    private GearAttack relay = GearAttack.IDLE;
    private GearAttack plan = GearAttack.IDLE;
    private int phaseInvulnTicks, staggerTimer, shieldTimer, wakeTimer;
    private boolean deployShield;
    private float healAccum, rotation, prevRotation;
    private String lastCaption = "";

    public GearGiantEntity(EntityType<? extends GearGiantEntity> type, Level level) {
        super(type, level);
        // 战斗属性改为可配置：构造后立即覆盖默认属性（读档/新生成都走这里），
        // 阶段阈值与 Boss 条都按 血量/上限 的比例计算，天然兼容任意上限。
        applyConfigAttributes();
    }

    /** 把配置中的血量/攻击/护甲/移速写回属性基底值。 */
    private void applyConfigAttributes() {
        applyBase(Attributes.MAX_HEALTH, Math.max(20.0D, ModConfigs.GIANT_MAX_HEALTH.get()));
        applyBase(Attributes.ATTACK_DAMAGE, Math.max(1.0D, ModConfigs.GIANT_ATTACK_DAMAGE.get()));
        applyBase(Attributes.ARMOR, Math.max(0.0D, ModConfigs.GIANT_ARMOR.get()));
        applyBase(Attributes.ARMOR_TOUGHNESS, Math.max(0.0D, ModConfigs.GIANT_ARMOR_TOUGHNESS.get()));
        applyBase(Attributes.MOVEMENT_SPEED,
                Mth.clamp(ModConfigs.GIANT_MOVEMENT_SPEED.get(), 0.05D, 1.0D));
        if (this.level().isClientSide) {
            if (this.getHealth() > this.getMaxHealth()) {
                this.setHealth(this.getMaxHealth());
            }
        } else {
            // 新生成即按配置上限满血出生；读档路径会在构造后用 NBT 的 Health 覆盖回来
            this.setHealth(this.getMaxHealth());
        }
    }

    private void applyBase(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr,
                           double value) {
        net.minecraft.world.entity.ai.attributes.AttributeInstance instance = this.getAttribute(attr);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1000.0)
                .add(Attributes.MOVEMENT_SPEED, 0.30)
                .add(Attributes.ATTACK_DAMAGE, 14.0)
                .add(Attributes.ARMOR, 12.0)
                .add(Attributes.ARMOR_TOUGHNESS, 6.0)
                .add(Attributes.FOLLOW_RANGE, 64.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    /** 统一在出招时折算伤害，投射物命中时直接使用发射时的数值。 */
    public float meleeDamage() {
        float phaseScale = 1.1F + 0.1F * (getGiantPhase() - 1);
        return (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * phaseScale * OUTGOING_DAMAGE_SCALE;
    }

    public float scaledSkillDamage(float base) {
        return base * Math.max(0.0F, ModConfigs.SKILL_DAMAGE_SCALE.get().floatValue()) * OUTGOING_DAMAGE_SCALE;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PHASE, 1);
        builder.define(STATUS, 0);
        builder.define(PLAN, new CompoundTag());
        builder.define(RELAY, new CompoundTag());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (RELAY.equals(key)) relay = GearAttack.decode(entityData.get(RELAY));
        if (PLAN.equals(key)) plan = GearAttack.decode(entityData.get(PLAN));
    }

    public void setPlan(GearAttack next) {
        entityData.set(PLAN, next.encode());
    }

    public GearAttack relay() { return relay; }
    public void setRelay(GearAttack shot) {
        if (!shot.equals(relay)) entityData.set(RELAY, shot.encode());
    }

    public GearAttack plan() { return plan; }
    public int getGiantPhase() { return entityData.get(PHASE); }
    public boolean isStaggered() { return has(EXPOSED); }
    public boolean isShieldActive() { return has(SHIELD); }
    public boolean isPhaseInvulnerable() { return has(SHIFT); }
    public boolean isHookReeling() { return has(REELING); }
    public boolean isWaking() { return has(STARTING); }
    public boolean canAttackNow() { return isAlive() && !isWaking() && !isStaggered() && !isPhaseInvulnerable(); }

    private boolean has(int bit) {
        return (entityData.get(STATUS) & bit) != 0;
    }

    private void flag(int bit, boolean on) {
        int current = entityData.get(STATUS);
        entityData.set(STATUS, on ? current | bit : current & ~bit);
    }

    public void setReeling(boolean reeling) { flag(REELING, reeling); }

    public void wake() {
        wakeTimer = 46;
        flag(STARTING, true);
    }

    public float gearAngle(float partialTick) {
        return Mth.lerp(partialTick, prevRotation, rotation);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && isAlive() && getGiantPhase() == 3) maintainResistance();
        if (level().isClientSide) {
            prevRotation = rotation;
            float speed = isPhaseInvulnerable() ? 0.72F : plan.move() == GearAttack.Move.IDLE
                    ? 0.07F * getGiantPhase() : 0.18F * getGiantPhase();
            if (isAlive() && !isStaggered()) rotation += speed;
        }
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return (phaseInvulnTicks > 0 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
                || super.isInvulnerableTo(source);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        if (phaseInvulnTicks > 0) {
            playSound(SoundEvents.SHIELD_BLOCK, 0.65F, 0.6F);
            return false;
        }
        if (isShieldActive()) playSound(SoundEvents.SHIELD_BLOCK, 0.8F, 0.8F);
        boolean hit = super.hurt(source, amount * (isStaggered() ? 1.5F : isShieldActive() ? 0.3F : 1F));
        if (hit && isAlive() && level() instanceof ServerLevel server) updatePhase(server);
        return hit;
    }

    private void updatePhase(ServerLevel level) {
        if (phaseInvulnTicks > 0) return;
        float hp = getHealth() / getMaxHealth();
        int phase = getGiantPhase();
        if (!(phase == 1 && hp <= 0.5F || phase == 2 && hp <= 0.25F)) return;
        interrupt();
        entityData.set(PHASE, ++phase);
        if (phase == 3) {
            dismissServants(level);
            maintainResistance();
        }
        deployShield = phase == 2;
        phaseInvulnTicks = ModConfigs.GIANT_PHASE_INVULN_TICKS.get();
        staggerTimer = 60;
        flag(SHIFT, phaseInvulnTicks > 0);
        flag(EXPOSED, phaseInvulnTicks == 0);
        playSound(SoundEvents.ANVIL_LAND, 1.6F, 0.55F);
        playSound(SoundEvents.BEACON_ACTIVATE, 1.5F, phase == 3 ? 0.65F : 0.85F);
        AnnounceUtil.broadcastTitle(level, position(), 96,
                Component.translatable("gear_giant.phase." + phase),
                Component.translatable("gear_giant.shift." + phase), null);
    }

    private void maintainResistance() {
        var effect = getEffect(MobEffects.DAMAGE_RESISTANCE);
        if (effect == null || (effect.getAmplifier() == 0 && !effect.isInfiniteDuration())) {
            addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,
                    MobEffectInstance.INFINITE_DURATION, 0, false, false, true));
        }
    }

    private void interrupt() {
        wakeTimer = shieldTimer = phaseInvulnTicks = staggerTimer = 0;
        healAccum = 0;
        deployShield = false;
        entityData.set(STATUS, 0);
        setRelay(GearAttack.IDLE);
        combatGoal.cancelAttack();
        getNavigation().stop();
        setDeltaMovement(0, getDeltaMovement().y, 0);
    }

    public void expose(int ticks) {
        if (!canAttackNow() || isShieldActive()) return;
        interrupt();
        staggerTimer = ticks;
        flag(EXPOSED, true);
        playSound(SoundEvents.ANVIL_BREAK, 1.2F, 0.85F);
    }

    private void summonServants(ServerLevel level) {
        int spawned = 0;
        // 先尝试等距的三个位置，遇到障碍再旋转整组候选点。
        double spacing = 2 * Math.PI / SERVANT_COUNT;
        for (int i = 0; i < SERVANT_COUNT * 3 && spawned < SERVANT_COUNT; i++) {
            double angle = (i % SERVANT_COUNT) * spacing + (i / SERVANT_COUNT) * spacing / 3;
            GearlingEntity servant = ModEntities.GEARLING.get().create(level);
            if (servant == null) break;
            servant.setPos(getX() + 3.5 * Math.cos(angle), getY() + 0.5, getZ() + 3.5 * Math.sin(angle));
            if (!level.noCollision(servant)) continue;
            servant.bind(this);
            servant.setTarget(getTarget());
            if (level.addFreshEntity(servant)) spawned++;
        }
        if (spawned == 0) return;
        shieldTimer = 500;
        flag(SHIELD, true);
        playSound(SoundEvents.BEACON_ACTIVATE, 1.2F, 0.6F);
        announce(level, "shield.on");
    }

    private void dismissServants(ServerLevel level) {
        for (GearlingEntity servant : level.getEntitiesOfClass(GearlingEntity.class,
                getBoundingBox().inflate(80), s -> s.belongsTo(this))) servant.discard();
    }

    private void tickShield(ServerLevel level) {
        if (--shieldTimer == 0) {
            flag(SHIELD, false);
            flag(HEALING, false);
            setRelay(GearAttack.IDLE);
            announce(level, "shield.off");
            return;
        }
        // Resolve broken links before a pending cannon hit, even between regular healing ticks.
        boolean impact = relay.move() == GearAttack.Move.RELAY
                && relay.elapsed(level.getGameTime()) == GearAttack.Move.RELAY.impact;
        if (tickCount % 5 != 0 && !impact) return;
        int links = level.getEntitiesOfClass(GearlingEntity.class, getBoundingBox().inflate(48),
                s -> s.isAlive() && s.belongsTo(this) && distanceToSqr(s) <= 48 * 48).size();
        if (links == 0) {
            flag(SHIELD, false);
            expose(50);
            announce(level, "shield.break");
            return;
        }
        if (tickCount % 5 != 0) return;
        boolean healing = ModConfigs.GEARLING_HEALING.get() && ModConfigs.GEARLING_HEAL_PER_SECOND.get() > 0;
        flag(HEALING, healing);
        if (healing) {
            healAccum += Math.min(links, ModConfigs.GEARLING_HEAL_LINK_CAP.get())
                    * ModConfigs.GEARLING_HEAL_PER_SECOND.get().floatValue() / 4;
            if (healAccum >= 0.5F) {
                heal(healAccum);
                healAccum = 0;
            }
        }
    }

    public void announce(ServerLevel level, String key) {
        AnnounceUtil.actionBar(level, position(), 64, Component.translatable("gear_giant." + key));
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        combatGoal = new GearGiantCombatGoal(this);
        goalSelector.addGoal(2, combatGoal);
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level)) return;
        if (wakeTimer > 0) {
            if (--wakeTimer == 0) flag(STARTING, false);
        } else if (phaseInvulnTicks > 0) {
            if (--phaseInvulnTicks == 0) {
                flag(SHIFT, false);
                flag(EXPOSED, true);
                playSound(SoundEvents.PISTON_CONTRACT, 1.6F, 0.55F);
                announce(level, "invuln.end");
            }
        } else if (staggerTimer > 0) {
            if (--staggerTimer == 0) {
                flag(EXPOSED, false);
                playSound(SoundEvents.ANVIL_USE, 1.2F, 0.85F);
                if (deployShield) {
                    deployShield = false;
                    summonServants(level);
                    combatGoal.openSecondPhase(level);
                }
            }
        } else if (shieldTimer > 0) {
            tickShield(level);
            if (isShieldActive()) combatGoal.tickRelay(level, shieldTimer);
        }
        updatePhase(level);
        syncBar();
    }

    private void syncBar() {
        String caption = isWaking() ? "start" : isPhaseInvulnerable() ? "shift" : isStaggered() ? "exposed"
                : isShieldActive() ? (has(HEALING) ? "linked" : "shield") : "phase" + getGiantPhase();
        if (!lastCaption.equals(caption)) {
            lastCaption = caption;
            bossEvent.setName(Component.translatable("gear_giant.bar." + caption, getDisplayName()));
            bossEvent.setColor(switch (caption) {
                case "shift", "start" -> BossEvent.BossBarColor.WHITE;
                case "linked", "shield" -> BossEvent.BossBarColor.GREEN;
                case "phase3" -> BossEvent.BossBarColor.RED;
                case "phase2" -> BossEvent.BossBarColor.BLUE;
                default -> BossEvent.BossBarColor.YELLOW;
            });
        }
        bossEvent.setProgress(getHealth() / getMaxHealth());
    }

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        if (level() instanceof ServerLevel server && !isAlive()) {
            interrupt();
            dismissServants(server);
            bossEvent.setProgress(0);
            playSound(SoundEvents.ANVIL_BREAK, 2F, 0.6F);
        }
    }
    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.bossEvent.addPlayer(player);
        this.bossEvent.setVisible(true);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossEvent.removePlayer(player);
    }

    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        this.bossEvent.removeAllPlayers();
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public int getBaseExperienceReward() {
        // 经验随配置血量小幅缩放：默认 1000 血约 200 点。
        return (int) Mth.clamp(this.getMaxHealth() * 0.2F, 50.0F, 800.0F);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.IRON_GOLEM_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.BEACON_DEACTIVATE;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.PISTON_CONTRACT;
    }

    @Override
    public SoundSource getSoundSource() {
        return SoundSource.HOSTILE;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(SoundEvents.ANVIL_HIT, 0.25F, 0.75F);
    }

    @Override
    public boolean canFreeze() {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("GgPhase", getGiantPhase());
        tag.putInt("GgStagger", staggerTimer);
        tag.putInt("GgShield", shieldTimer);
        tag.putInt("GgInvuln", phaseInvulnTicks);
        tag.putBoolean("GgDeploy", deployShield);
        tag.putInt("GgWake", wakeTimer);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(PHASE, Mth.clamp(tag.getInt("GgPhase"), 1, 3));
        staggerTimer = tag.getInt("GgStagger");
        shieldTimer = tag.getInt("GgShield");
        phaseInvulnTicks = tag.getInt("GgInvuln");
        wakeTimer = tag.getInt("GgWake");
        deployShield = tag.contains("GgDeploy") ? tag.getBoolean("GgDeploy")
                : getGiantPhase() == 2 && staggerTimer > 0;
        if (phaseInvulnTicks > 0 && staggerTimer == 0) staggerTimer = 60;
        flag(EXPOSED, staggerTimer > 0 && phaseInvulnTicks == 0);
        flag(SHIELD, shieldTimer > 0);
        flag(SHIFT, phaseInvulnTicks > 0);
        flag(STARTING, wakeTimer > 0);
        syncBar();
    }
}

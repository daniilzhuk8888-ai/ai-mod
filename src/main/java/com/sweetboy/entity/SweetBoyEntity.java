package com.sweetboy.entity;

import com.sweetboy.network.NetworkHandler;
import com.sweetboy.network.OpenMenuPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Сладкий — милый парень-компаньон.
 *
 * "Интеллект":
 *  - у каждого игрока своя симпатия (0..100), которая растёт от ласки/подарков и падает от ударов;
 *  - настроение (спокоен / счастлив / грустит / хочет спать / напуган) считается из потребностей и окружения;
 *  - потребности: энергия (устаёт, сам садится отдыхать ночью) и счастье (медленно падает без внимания);
 *  - решает сам: стесняется и отказывает, если симпатии мало; не любит спам одним и тем же действием;
 *  - боится монстров и убегает, любит сладости и идёт за теми, кто их держит;
 *  - здоровается с теми, к кому хорошо относится.
 */
public class SweetBoyEntity extends PathfinderMob {

    public enum Mood { CALM, HAPPY, SAD, SLEEPY, SCARED }

    public static final int ANIM_NONE = 0;
    public static final int ANIM_PAT = 1;
    public static final int ANIM_HUG = 2;
    public static final int ANIM_KISS = 3;

    private static final int LINE_VARIANTS = 2;

    private static final EntityDataAccessor<Optional<UUID>> OWNER =
            SynchedEntityData.defineId(SweetBoyEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Boolean> SITTING =
            SynchedEntityData.defineId(SweetBoyEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> MOOD =
            SynchedEntityData.defineId(SweetBoyEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ANIM =
            SynchedEntityData.defineId(SweetBoyEntity.class, EntityDataSerializers.INT);

    // память (только сервер)
    private final Map<UUID, Integer> affection = new HashMap<>();
    private final Map<String, Long> cooldowns = new HashMap<>();
    private final Map<UUID, Long> lastGreet = new HashMap<>();

    private int energy = 100;
    private int happiness = 60;
    private boolean autoSat = false;
    private int animTimer = 0;
    private int giftHoldTicks = 0;
    private int lastHurtTick = -1000;

    public SweetBoyEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        if (getNavigation() instanceof GroundPathNavigation nav) {
            nav.setCanOpenDoors(true);
            nav.setCanFloat(true);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.27D)
                .add(Attributes.FOLLOW_RANGE, 32.0D);
    }

    // ------------------------------------------------------------ ИИ

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new StayGoal(this));
        this.goalSelector.addGoal(2, new PanicGoal(this, 1.5D));
        this.goalSelector.addGoal(3, new AvoidEntityGoal<>(this, Monster.class, 8.0F, 1.0D, 1.4D));
        this.goalSelector.addGoal(4, new FollowOwnerGoal(this));
        this.goalSelector.addGoal(5, new TemptGoal(this, 1.1D, Ingredient.of(
                Items.COOKIE, Items.CAKE, Items.PUMPKIN_PIE, Items.HONEY_BOTTLE, Items.SWEET_BERRIES), false));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8D));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 6.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    /** Стоит на месте, пока его попросили посидеть (или он сам устал). */
    private static class StayGoal extends Goal {
        private final SweetBoyEntity boy;

        StayGoal(SweetBoyEntity boy) {
            this.boy = boy;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return boy.isSitting();
        }

        @Override
        public void start() {
            boy.getNavigation().stop();
        }
    }

    /** Идёт за хозяином, телепортируется, если тот слишком далеко. */
    private static class FollowOwnerGoal extends Goal {
        private final SweetBoyEntity boy;
        private Player owner;
        private int recalc;

        FollowOwnerGoal(SweetBoyEntity boy) {
            this.boy = boy;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            UUID id = boy.getOwnerUUID();
            if (id == null || boy.isSitting()) return false;
            Player p = boy.level().getPlayerByUUID(id);
            if (p == null || p.isSpectator() || !p.isAlive()) return false;
            if (boy.distanceToSqr(p) < 16.0D) return false;
            owner = p;
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return owner != null && owner.isAlive() && !boy.isSitting()
                    && !boy.getNavigation().isDone() && boy.distanceToSqr(owner) > 4.0D;
        }

        @Override
        public void start() {
            recalc = 0;
        }

        @Override
        public void stop() {
            owner = null;
            boy.getNavigation().stop();
        }

        @Override
        public void tick() {
            boy.getLookControl().setLookAt(owner, 10.0F, boy.getMaxHeadXRot());
            if (--recalc <= 0) {
                recalc = 10;
                if (boy.distanceToSqr(owner) >= 576.0D) {
                    boy.teleportTo(owner.getX() + boy.random.nextInt(3) - 1, owner.getY(),
                            owner.getZ() + boy.random.nextInt(3) - 1);
                    boy.getNavigation().stop();
                } else {
                    boy.getNavigation().moveTo(owner, 1.2D);
                }
            }
        }
    }

    // ------------------------------------------------------------ данные

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(OWNER, Optional.empty());
        this.entityData.define(SITTING, false);
        this.entityData.define(MOOD, Mood.CALM.ordinal());
        this.entityData.define(ANIM, ANIM_NONE);
    }

    public UUID getOwnerUUID() {
        return this.entityData.get(OWNER).orElse(null);
    }

    public boolean isSitting() {
        return this.entityData.get(SITTING);
    }

    public void setSitting(boolean sitting) {
        this.entityData.set(SITTING, sitting);
        if (sitting) getNavigation().stop();
    }

    public Mood getMood() {
        Mood[] all = Mood.values();
        return all[Mth.clamp(this.entityData.get(MOOD), 0, all.length - 1)];
    }

    public int getAnim() {
        return this.entityData.get(ANIM);
    }

    public int getAffection(UUID id) {
        return affection.getOrDefault(id, 0);
    }

    public void addAffection(UUID id, int delta) {
        affection.put(id, Mth.clamp(getAffection(id) + delta, 0, 100));
    }

    public static String levelKey(int affection) {
        if (affection >= 70) return "beloved";
        if (affection >= 40) return "close";
        if (affection >= 15) return "friend";
        return "stranger";
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        UUID owner = getOwnerUUID();
        if (owner != null) tag.putUUID("Owner", owner);
        tag.putBoolean("Sitting", isSitting());
        tag.putBoolean("AutoSat", autoSat);
        tag.putInt("Energy", energy);
        tag.putInt("Happiness", happiness);
        CompoundTag aff = new CompoundTag();
        for (Map.Entry<UUID, Integer> e : affection.entrySet()) {
            aff.putInt(e.getKey().toString(), e.getValue());
        }
        tag.put("Affection", aff);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("Owner")) this.entityData.set(OWNER, Optional.of(tag.getUUID("Owner")));
        this.entityData.set(SITTING, tag.getBoolean("Sitting"));
        autoSat = tag.getBoolean("AutoSat");
        if (tag.contains("Energy")) energy = tag.getInt("Energy");
        if (tag.contains("Happiness")) happiness = tag.getInt("Happiness");
        affection.clear();
        CompoundTag aff = tag.getCompound("Affection");
        for (String key : aff.getAllKeys()) {
            try {
                affection.put(UUID.fromString(key), aff.getInt(key));
            } catch (IllegalArgumentException ignored) {
                // битый ключ — пропускаем
            }
        }
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    // ------------------------------------------------------------ тик

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();

        if (animTimer > 0 && --animTimer == 0) {
            this.entityData.set(ANIM, ANIM_NONE);
        }
        if (giftHoldTicks > 0 && --giftHoldTicks == 0) {
            setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
        if (tickCount % 20 != 0) return;

        updateNeeds();
        updateMood();
        autoRest();
        greetNearby();
    }

    private boolean isNightNow() {
        if (level().dimensionType().hasFixedTime()) return false;
        long t = level().getDayTime() % 24000L;
        return t >= 13000L && t < 23000L;
    }

    private void updateNeeds() {
        if (isSitting()) {
            energy = Math.min(100, energy + 3);
        } else if (tickCount % 100 == 0) {
            energy = Math.max(0, energy - 1);
        }
        if (tickCount % 600 == 0) {
            happiness = Math.max(20, happiness - 1);
        }
    }

    private void updateMood() {
        boolean danger = getHealth() < 6.0F
                || tickCount - lastHurtTick < 100
                || !level().getEntitiesOfClass(Monster.class, getBoundingBox().inflate(8.0D), Monster::isAlive).isEmpty();
        Mood m;
        if (danger) m = Mood.SCARED;
        else if (energy < 20 || (isNightNow() && getOwnerUUID() == null)) m = Mood.SLEEPY;
        else if (happiness < 25) m = Mood.SAD;
        else if (happiness >= 70) m = Mood.HAPPY;
        else m = Mood.CALM;
        this.entityData.set(MOOD, m.ordinal());
    }

    /** Сам садится отдыхать, когда устал или наступила ночь (если ни за кем не ходит). */
    private void autoRest() {
        Mood m = getMood();
        if (m == Mood.SLEEPY && !isSitting() && getOwnerUUID() == null) {
            setSitting(true);
            autoSat = true;
        } else if (autoSat && isSitting() && m != Mood.SLEEPY && energy >= 60) {
            setSitting(false);
            autoSat = false;
        }
    }

    private void greetNearby() {
        Mood m = getMood();
        if (m == Mood.SLEEPY || m == Mood.SCARED) return;
        Player p = level().getNearestPlayer(this, 6.0D);
        if (!(p instanceof ServerPlayer sp)) return;
        int aff = getAffection(sp.getUUID());
        if (aff < 25) return;
        long now = level().getGameTime();
        Long last = lastGreet.get(sp.getUUID());
        if (last != null && now - last < 6000L) return;
        lastGreet.put(sp.getUUID(), now);
        getLookControl().setLookAt(sp, 30.0F, 30.0F);
        particles(ParticleTypes.HEART, 3);
        say(sp, aff >= 50 ? "greet.close" : "greet.friend");
    }

    // ------------------------------------------------------------ взаимодействие

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!level().isClientSide && player instanceof ServerPlayer sp) {
            getNavigation().stop();
            getLookControl().setLookAt(player, 30.0F, 30.0F);
            sendState(sp, talkLine(sp.getUUID()));
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    public void sendState(ServerPlayer player, String line) {
        NetworkHandler.CHANNEL.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> player),
                new OpenMenuPacket(getId(), getAffection(player.getUUID()), getMood().ordinal(),
                        player.getUUID().equals(getOwnerUUID()), isSitting(), line));
    }

    /** Применяет действие и возвращает ключ фразы, которую он скажет в ответ. */
    public String handleAction(ServerPlayer p, SweetBoyAction action) {
        UUID id = p.getUUID();
        int aff = getAffection(id);
        Mood mood = getMood();
        getLookControl().setLookAt(p, 30.0F, 30.0F);

        switch (action) {
            case PAT: {
                if (mood == Mood.SCARED && aff < 15) return line("refuse.scared");
                if (onCooldown(id, action, 600)) {
                    happiness = Math.max(0, happiness - 2);
                    return line("pat.enough");
                }
                addAffection(id, mood == Mood.SAD ? 3 : 2);
                happiness = Math.min(100, happiness + 8);
                playAnim(ANIM_PAT);
                particles(ParticleTypes.HEART, 5);
                playSound(SoundEvents.CAT_PURR, 1.0F, 1.3F);
                return line("pat.ok");
            }
            case HUG: {
                if (mood == Mood.SLEEPY) return line("refuse.sleepy");
                if (aff < 10) {
                    particles(ParticleTypes.CLOUD, 4);
                    return line("hug.shy");
                }
                if (onCooldown(id, action, 1200)) return line("hug.enough");
                boolean comfort = mood == Mood.SAD || mood == Mood.SCARED;
                addAffection(id, comfort ? 6 : 3);
                happiness = Math.min(100, happiness + 12);
                playAnim(ANIM_HUG);
                particles(ParticleTypes.HEART, 8);
                playSound(SoundEvents.VILLAGER_YES, 1.0F, 1.4F);
                p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0));
                return line(comfort ? "hug.comfort" : "hug.ok");
            }
            case KISS: {
                if (mood == Mood.SLEEPY) return line("refuse.sleepy");
                if (mood == Mood.SCARED) return line("refuse.scared");
                if (aff < 25) {
                    particles(ParticleTypes.CLOUD, 4);
                    return line("kiss.shy");
                }
                if (onCooldown(id, action, 2400)) return line("kiss.enough");
                addAffection(id, 4);
                happiness = Math.min(100, happiness + 15);
                playAnim(ANIM_KISS);
                particles(ParticleTypes.HEART, 10);
                particles(ParticleTypes.HAPPY_VILLAGER, 6);
                playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.6F);
                p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 600, 0));
                return line("kiss.ok");
            }
            case COMPLIMENT: {
                if (mood == Mood.SLEEPY) return line("refuse.sleepy");
                if (onCooldown(id, action, 1200)) return line("compliment.enough");
                addAffection(id, aff < 40 ? 2 : 1);
                happiness = Math.min(100, happiness + 6);
                particles(ParticleTypes.HAPPY_VILLAGER, 5);
                playSound(SoundEvents.ALLAY_ITEM_GIVEN, 1.0F, 1.5F);
                return line("compliment.ok");
            }
            case GIFT: {
                ItemStack held = p.getMainHandItem();
                int value = giftValue(held);
                if (value <= 0) return line("gift.none");
                if (onCooldown(id, action, 100)) return line("gift.enough");
                ItemStack shown = held.copy();
                shown.setCount(1);
                setItemSlot(EquipmentSlot.MAINHAND, shown);
                giftHoldTicks = 60;
                if (!p.getAbilities().instabuild) held.shrink(1);
                addAffection(id, value);
                happiness = Math.min(100, happiness + 15);
                heal(2.0F);
                particles(ParticleTypes.HEART, 7);
                playSound(SoundEvents.ALLAY_ITEM_GIVEN, 1.0F, 1.0F);
                return line("gift.ok");
            }
            case TALK: {
                happiness = Math.min(100, happiness + 1);
                return talkLine(id);
            }
            case FOLLOW: {
                if (id.equals(getOwnerUUID())) {
                    this.entityData.set(OWNER, Optional.empty());
                    getNavigation().stop();
                    return line("follow.stop");
                }
                if (mood == Mood.SLEEPY && aff < 40) return line("refuse.sleepy");
                UUID owner = getOwnerUUID();
                if (aff < 10 || (owner != null && aff <= getAffection(owner))) return line("follow.no");
                this.entityData.set(OWNER, Optional.of(id));
                setSitting(false);
                autoSat = false;
                particles(ParticleTypes.NOTE, 3);
                return line("follow.yes");
            }
            case SIT: {
                if (aff < 5) return line("follow.no");
                if (isSitting()) {
                    setSitting(false);
                    autoSat = false;
                    return line("sit.off");
                }
                setSitting(true);
                autoSat = false;
                return line("sit.on");
            }
            default:
                return line("talk.stranger");
        }
    }

    public String talkLine(UUID id) {
        switch (getMood()) {
            case SCARED: return line("talk.scared");
            case SLEEPY: return line("talk.sleepy");
            case SAD: return line("talk.sad");
            default: return line("talk." + levelKey(getAffection(id)));
        }
    }

    private static int giftValue(ItemStack s) {
        if (s.isEmpty()) return 0;
        if (s.is(Items.COOKIE) || s.is(Items.CAKE) || s.is(Items.PUMPKIN_PIE)
                || s.is(Items.HONEY_BOTTLE) || s.is(Items.SWEET_BERRIES)) return 5;
        if (s.is(ItemTags.FLOWERS)) return 6;
        if (s.is(Items.GOLDEN_APPLE) || s.is(Items.ENCHANTED_GOLDEN_APPLE)) return 8;
        if (s.is(Items.APPLE) || s.is(Items.SUGAR)) return 3;
        return 0;
    }

    // ------------------------------------------------------------ реакции

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide) {
            if (source.getEntity() instanceof ServerPlayer sp) {
                addAffection(sp.getUUID(), -15);
                happiness = Math.max(0, happiness - 30);
                say(sp, "hurt");
                if (sp.getUUID().equals(getOwnerUUID())) {
                    this.entityData.set(OWNER, Optional.empty());
                }
            }
            lastHurtTick = tickCount;
            if (isSitting()) {
                setSitting(false);
                autoSat = false;
            }
        }
        return super.hurt(source, amount);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PLAYER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PLAYER_DEATH;
    }

    // ------------------------------------------------------------ утилиты

    private boolean onCooldown(UUID id, SweetBoyAction action, int ticks) {
        String key = id + ":" + action.name();
        long now = level().getGameTime();
        Long until = cooldowns.get(key);
        if (until != null && now < until) return true;
        cooldowns.put(key, now + ticks);
        return false;
    }

    private void playAnim(int anim) {
        this.entityData.set(ANIM, anim);
        animTimer = 40;
    }

    private void particles(ParticleOptions type, int count) {
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(type, getX(), getEyeY() + 0.3D, getZ(), count, 0.3D, 0.3D, 0.3D, 0.02D);
        }
    }

    private String line(String base) {
        return "sweetboy.line." + base + "." + (1 + this.random.nextInt(LINE_VARIANTS));
    }

    private void say(ServerPlayer p, String base) {
        p.sendSystemMessage(Component.empty()
                .append(getDisplayName().copy().withStyle(ChatFormatting.LIGHT_PURPLE))
                .append(Component.literal(": "))
                .append(Component.translatable(line(base))));
    }

    public static String moodKey(Mood mood) {
        return mood.name().toLowerCase(Locale.ROOT);
    }
}

package com.worldtraveler.explorerstools.picket;

import com.worldtraveler.explorerstools.ModLang;
import com.worldtraveler.explorerstools.registry.ModEntities;
import com.worldtraveler.explorerstools.registry.ModItems;
import com.worldtraveler.explorerstools.util.Feedback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * The head of a pin driven into the face of a block: a plain picket pin, or the end of a picket line. Any number of
 * ordinary leads can be tied to either. An entity rather than a block, so that it takes up no
 * room, several fit on one face, and it can hold a leash.
 */
public class PicketPinEntity extends Entity {

    /** Half as wide as the head looks. */
    private static final double HALF_WIDTH = 2 / 16.0;
    /** From the middle of a face to the middle of a corner slot, which leaves a pixel between the head and the edge. */
    private static final double CORNER = 5 / 16.0;
    /** The entity's position is this far out from the face, so that it is in the open block, and lit as such. */
    public static final double OFFSET = 1 / 32.0;
    private static final int CHECK_INTERVAL = 10;

    private static final EntityDataAccessor<Direction> FACE = SynchedEntityData.defineId(PicketPinEntity.class, EntityDataSerializers.DIRECTION);
    private static final EntityDataAccessor<Boolean> LINE = SynchedEntityData.defineId(PicketPinEntity.class, EntityDataSerializers.BOOLEAN);

    /** The animal on the picket line. A line can outlast its animal, when other animals are tied to it as well. */
    @Nullable
    private UUID animal;

    public PicketPinEntity(EntityType<? extends PicketPinEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    // Placing

    /** A pin in the slot nearest the click: one in each corner of a face, and one in the middle. Not in the level yet. */
    static PicketPinEntity at(UseOnContext context) {
        PicketPinEntity pin = new PicketPinEntity(ModEntities.PICKET_PIN.get(), context.getLevel());
        Direction face = context.getClickedFace();
        BlockPos block = context.getClickedPos();
        Vec3 clicked = context.getClickLocation().subtract(Vec3.atCenterOf(block));
        double fromMiddle = 0;
        for (Direction.Axis axis : Direction.Axis.values()) {
            fromMiddle += axis == face.getAxis() ? 0 : Math.abs(clicked.get(axis));
        }
        boolean corner = fromMiddle > CORNER && !isOnFencePost(context);
        pin.entityData.set(FACE, face);
        pin.setPos(Vec3.atCenterOf(block).add(along(face, Direction.Axis.X, clicked, corner), along(face, Direction.Axis.Y, clicked, corner),
                along(face, Direction.Axis.Z, clicked, corner)));
        return pin;
    }

    /** From the middle of the block. */
    private static double along(Direction face, Direction.Axis axis, Vec3 clicked, boolean corner) {
        if (face.getAxis() == axis) {
            return face.getAxisDirection().getStep() * (0.5 + OFFSET);
        }
        return !corner ? 0 : clicked.get(axis) < 0 ? -CORNER : CORNER;
    }

    /** Whether the click was on the very top of a fence post, which is just wide enough for one pin. To a click, its rails are as high. */
    static boolean isOnFencePost(UseOnContext context) {
        Vec3 clicked = context.getClickLocation().subtract(Vec3.atCenterOf(context.getClickedPos()));
        return context.getClickedFace() == Direction.UP && isFenceTop(context.getLevel(), context.getClickedPos())
                && Math.max(Math.abs(clicked.x), Math.abs(clicked.z)) < HALF_WIDTH + 0.01;
    }

    private static boolean isFenceTop(Level level, BlockPos pos) {
        return level.getBlockState(pos).is(BlockTags.FENCES) && !level.getBlockState(pos.above()).is(BlockTags.FENCES);
    }

    private boolean isSupported() {
        BlockPos support = support();
        return level().getBlockState(support).isFaceSturdy(level(), support, face()) || face() == Direction.UP && isFenceTop(level(), support);
    }

    static boolean canPlace(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        PicketPinEntity placed = at(context);
        return (isOnFencePost(context) || level.getBlockState(pos).isFaceSturdy(level, pos, context.getClickedFace()))
                && (player == null || player.mayUseItemAt(pos.relative(context.getClickedFace()), context.getClickedFace(), context.getItemInHand()))
                && level.getEntitiesOfClass(PicketPinEntity.class, placed.getBoundingBox().deflate(1 / 32.0), pin -> pin.face() == placed.face()).isEmpty();
    }

    /** Makes this the end of the animal's picket line. */
    void setLine(Mob animal) {
        entityData.set(LINE, true);
        this.animal = animal.getUUID();
    }

    public Direction face() {
        return entityData.get(FACE);
    }

    boolean holds(Mob animal) {
        return animal.getUUID().equals(this.animal);
    }

    /** The block it is stuck in. */
    private BlockPos support() {
        return BlockPos.containing(position().relative(face(), -0.1));
    }

    private ItemStack asItem() {
        return new ItemStack(entityData.get(LINE) ? ModItems.PICKET_LINE.get() : ModItems.PICKET_PIN.get());
    }

    @Nullable
    private Mob picketed() {
        return animal != null && level() instanceof ServerLevel level && level.getEntity(animal) instanceof Mob mob
                && mob.getLeashHolder() == this ? mob : null;
    }

    // Using it

    /** Ties whatever the player has on leads to it. Crouching takes every lead off it instead, but not a picket line. */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (level().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player.isSecondaryUseActive()) {
            return popLeads(player);
        }
        List<Entity> animals = PicketLines.onLeads(level(), position(), player);
        animals.removeIf(other -> other.distanceTo(this) > PicketLines.REACH);
        if (animals.isEmpty()) {
            return InteractionResult.PASS;
        }
        PicketLines.leashAll(animals, this);
        playSound(SoundEvents.LEASH_KNOT_PLACE);
        return InteractionResult.CONSUME;
    }

    private InteractionResult popLeads(Player player) {
        List<Entity> animals = PicketLines.onLeads(level(), position(), this);
        if (animals.isEmpty() || !level().mayInteract(player, support())) {
            return InteractionResult.PASS;
        }
        animals.forEach(animal -> ((Leashable) animal).dropLeash(true, true));
        playSound(SoundEvents.LEASH_KNOT_BREAK);
        return InteractionResult.CONSUME;
    }

    @Override
    public boolean skipAttackInteraction(Entity attacker) {
        return attacker instanceof Player player
                && (!level().mayInteract(player, support()) || hurt(damageSources().playerAttack(player), 0));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isInvulnerableTo(source)) {
            return false;
        }
        if (!level().isClientSide && !isRemoved()) {
            if (source.getDirectEntity() instanceof Player player) {
                takeUp(player);
            } else {
                pop();
            }
        }
        return true;
    }

    /** Pulled out by hand: the player gets the pin or line, and leads everything that was tied to it. */
    private void takeUp(Player player) {
        Mob tied = picketed();
        if (tied == null) {
            handOver(player);
            return;
        }
        Inventory inventory = player.getInventory();
        int slot = player.getMainHandItem().isEmpty() ? inventory.selected : inventory.getFreeSlot();
        if (slot < 0) {
            // On the ground, the line couldn't stay tied.
            Feedback.actionBar(player, ModLang.PICKET_NO_ROOM);
            return;
        }
        ItemStack line = asItem();
        inventory.setItem(slot, line);
        PicketLines.tie(line, tied, player);
        release(player);
    }

    /** As {@link #takeUp}, once nothing is on the picket line itself. */
    void handOver(Player player) {
        ItemStack item = asItem();
        if (!(player.hasInfiniteMaterials() && player.getInventory().contains(item)) && !player.getInventory().add(item)) {
            player.drop(item, false);
        }
        release(player);
    }

    private void release(Player player) {
        PicketLines.leashAll(PicketLines.onLeads(level(), position(), this), player);
        playSound(SoundEvents.LEASH_KNOT_BREAK);
        discard();
    }

    /** Its block is gone, or something blew it out. Animals on leads drop those themselves, once their holder is gone. */
    private void pop() {
        Mob tied = picketed();
        if (tied != null) {
            PicketLines.free(tied);
        }
        spawnAtLocation(asItem());
        playSound(SoundEvents.LEASH_KNOT_BREAK);
        discard();
    }

    /** The animal on the picket line died or broke away. */
    void onSnapped(Mob animal) {
        if (!holds(animal)) {
            return;
        }
        if (isRemoved()) {
            // Removed by a command, say. One that is only unloaded still has its line.
            if (getRemovalReason().shouldDestroy()) {
                animal.spawnAtLocation(asItem());
            }
            return;
        }
        this.animal = null;
        if (PicketLines.onLeads(level(), position(), this).isEmpty()) {
            animal.spawnAtLocation(asItem());
            discard();
        }
    }

    @Override
    public ItemStack getPickResult() {
        return asItem();
    }

    // Staying put

    @Override
    public void tick() {
        if (!level().isClientSide) {
            checkBelowWorld();
            if (!isRemoved() && tickCount % CHECK_INTERVAL == 0 && !isSupported()) {
                pop();
            }
        }
    }

    @Override
    public void move(MoverType type, Vec3 movement) {
    }

    @Override
    public void push(double x, double y, double z) {
    }

    @Override
    public void thunderHit(ServerLevel level, LightningBolt lightning) {
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE;
    }

    @Override
    protected boolean repositionEntityAfterLoad() {
        return false;
    }

    // Shape

    /** A little larger than it looks, to be easier to click. */
    @Override
    protected AABB makeBoundingBox() {
        Direction face = face();
        double wide = HALF_WIDTH + 1 / 32.0;
        double deep = 1 / 16.0;
        Vec3 middle = position().relative(face, deep - OFFSET);
        return new AABB(middle, middle).inflate(face.getStepX() == 0 ? wide : deep, face.getStepY() == 0 ? wide : deep, face.getStepZ() == 0 ? wide : deep);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (FACE.equals(key)) {
            setBoundingBox(makeBoundingBox());
        }
    }

    @Override
    public void refreshDimensions() {
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    /** Arrows fly past: a hit from afar shouldn't let animals go. */
    @Override
    public boolean canBeHitByProjectile() {
        return false;
    }

    @Override
    public Vec3 getRopeHoldPosition(float partialTicks) {
        return position().relative(face(), 1 / 16.0 - OFFSET);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 64 * 64;
    }

    // Saving

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(FACE, Direction.UP);
        builder.define(LINE, false);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putByte("Face", (byte) face().get3DDataValue());
        tag.putBoolean("Line", entityData.get(LINE));
        if (animal != null) {
            tag.putUUID("Animal", animal);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(FACE, Direction.from3DDataValue(tag.getByte("Face")));
        entityData.set(LINE, tag.getBoolean("Line"));
        animal = tag.hasUUID("Animal") ? tag.getUUID("Animal") : null;
    }
}

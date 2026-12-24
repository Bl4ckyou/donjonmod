package com.dungeonmod.block;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventories;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.math.BlockPos;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** Bloc-Entité conteneur des coffres de récompense, avec animation GeckoLib du couvercle. */
public class RewardChestBlockEntity extends LootableContainerBlockEntity implements GeoBlockEntity {
    private DefaultedList<ItemStack> inventory = DefaultedList.ofSize(27, ItemStack.EMPTY);
    private int openCount = 0;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public RewardChestBlockEntity(BlockPos pos, BlockState state) {
        super(RewardChests.BLOCK_ENTITY_TYPE, pos, state);
    }

    @Override public int size() { return 27; }

    @Override
    protected Text getContainerName() {
        return RewardChests.displayName(getCachedState().getBlock());
    }

    @Override
    protected DefaultedList<ItemStack> getHeldStacks() { return inventory; }

    @Override
    protected void setHeldStacks(DefaultedList<ItemStack> inventory) { this.inventory = inventory; }

    @Override
    protected ScreenHandler createScreenHandler(int syncId, PlayerInventory playerInventory) {
        return GenericContainerScreenHandler.createGeneric9x3(syncId, playerInventory, this);
    }

    @Override
    protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(nbt, registries);
        inventory = DefaultedList.ofSize(size(), ItemStack.EMPTY);
        if (!readLootTable(nbt)) Inventories.readNbt(nbt, inventory, registries);
    }

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(nbt, registries);
        if (!writeLootTable(nbt)) Inventories.writeNbt(nbt, inventory, registries);
    }

    @Override
    public void onOpen(PlayerEntity player) {
        if (removed || player.isSpectator()) return;
        openCount++;
        if (openCount == 1) {
            playLidSound(SoundEvents.BLOCK_CHEST_OPEN, 1.0f);
            triggerAnim("lid", "open");
        }
    }

    @Override
    public void onClose(PlayerEntity player) {
        if (removed || player.isSpectator()) return;
        openCount = Math.max(0, openCount - 1);
        if (openCount == 0) {
            playLidSound(SoundEvents.BLOCK_CHEST_CLOSE, 1.0f);
            triggerAnim("lid", "close");
        }
    }

    private void playLidSound(net.minecraft.sound.SoundEvent event, float pitch) {
        if (getWorld() == null) return;
        getWorld().playSound(null, pos, event, SoundCategory.BLOCKS, 0.55f, pitch);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<RewardChestBlockEntity> ctrl = new AnimationController<>(this, "lid", 0,
            state -> state.setAndContinue(RawAnimation.begin().thenLoop("idle")));
        ctrl.triggerableAnim("open", RawAnimation.begin().thenPlayAndHold("open"));
        ctrl.triggerableAnim("close", RawAnimation.begin().thenPlayAndHold("close"));
        controllers.add(ctrl);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}

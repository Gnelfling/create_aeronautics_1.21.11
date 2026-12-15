package dev.simulated_team.simulated.multiloader.inventory;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class ContainerSlot implements NBTSerializable, SlotAccess {

    public static final ContainerSlot EMPTY = new ContainerSlot();

    private final int index;
    private final AbstractContainer parent;

    private Item type;
    private ItemStack stack;

    public ContainerSlot() {
        this.index = -1;
        this.parent = null;

        this.type = ItemStack.EMPTY.getItem();
        this.stack = ItemStack.EMPTY;
    }

    public ContainerSlot(final int slot, final ItemStack stack, final Item type, final AbstractContainer parent) {
        this.index = slot;
        this.stack = stack;
        this.type = type;
        this.parent = parent;

        //populate the parent's fields
        parent.populateFields(this);
    }

    public static ContainerSlot of(final int slot, final Item type, final AbstractContainer parent) {
        return of(slot, new ItemStack(type), parent);
    }

    public static ContainerSlot of(final int slot, final ItemStack stack, final AbstractContainer parent) {
        return new ContainerSlot(slot, stack, stack.getItem(), parent);
    }

    public int insertStack(final ItemInfoWrapper info, final int maxAmount, final boolean simulate) {
        if (maxAmount <= 0 || info == null || !this.canInsert(info)) return 0;
        final ItemStack incoming = ItemInfoWrapper.generateFromInfo(info);
        if (incoming.isEmpty() || (!stack.isEmpty() && !ItemStack.isSameItemSameComponents(stack, incoming))) {
            return 0;
        }
        final int space = Math.min(parent.getMaxStackSize(), incoming.getMaxStackSize()) - stack.getCount();
        final int inserted = Math.max(0, Math.min(space, maxAmount));
        if (!simulate && inserted > 0) {
            this.setStack(incoming.copyWithCount(stack.getCount() + inserted));
        }
        return inserted;
    }

    public int extractStack(final ItemInfoWrapper info, final int maxAmount, final boolean simulate) {
        if (maxAmount <= 0 || stack.isEmpty() || !this.canExtract()) return 0;
        if (info != null && !ItemStack.isSameItemSameComponents(stack, ItemInfoWrapper.generateFromInfo(info))) {
            return 0;
        }
        final int extracted = Math.min(stack.getCount(), maxAmount);
        if (!simulate) this.setStack(stack.copyWithCount(stack.getCount() - extracted));
        return extracted;
    }

    public void shrink(final long amountToShrink) {
        ItemStack copied = this.getStack().copy();

        if (copied.getCount() - amountToShrink <= 0) {
            copied = ItemStack.EMPTY;
        } else {
            copied.shrink((int) amountToShrink);
        }

        this.setStack(copied);
    }

    public boolean canInsert(final ItemInfoWrapper info) {
        return this.parent.canInsertItem(info, this);
    }

    public boolean canExtract() {
        return this.parent.canExtractFromSlot(this);
    }

    public boolean isEmpty() {
        return this == EMPTY || this.getStack().isEmpty();
    }

    public void setStack(final ItemStack stack) {
        this.parent.onStackItemChange(this, this.getStack(), stack);

        this.stack = stack;
        this.type = stack.getItem();

        this.parent.setChanged();
    }

    public int getIndex() {
        return this.index;
    }

    public ItemStack getStack() {
        return this.stack;
    }

    @Override
    public ItemStack get() {
        return getStack();
    }

    @Override
    public boolean set(final ItemStack stack) {
        if (this.parent == null) {
            return false;
        }
        setStack(stack);
        return true;
    }

    public Item getType() {
        return this.type;
    }

    public AbstractContainer getParent() {
        return this.parent;
    }

    public void clear() {
        this.stack = ItemStack.EMPTY;
        this.type = Items.AIR;
    }

    @Override
    public CompoundTag write(final HolderLookup.Provider provider) {
        final CompoundTag slotTag = new CompoundTag();

        slotTag.putInt("index", this.getIndex());
        if (!this.getStack().isEmpty()) {
            slotTag.store("item", ItemStack.CODEC, provider.createSerializationContext(NbtOps.INSTANCE), stack);
        }

        return slotTag;
    }

    @Override
    public void read(final HolderLookup.Provider provider, final CompoundTag nbt) {
        // Loading must not fire transfer callbacks or send packets for half-loaded blocks.
        this.stack = nbt.read("item", ItemStack.CODEC, provider.createSerializationContext(NbtOps.INSTANCE))
                .orElse(ItemStack.EMPTY);
        this.type = this.stack.getItem();
    }
}

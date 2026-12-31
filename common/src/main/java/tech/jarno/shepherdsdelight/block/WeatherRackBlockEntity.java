package tech.jarno.shepherdsdelight.block;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.BlockPositionSource;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.GameEventListener;
import net.minecraft.world.level.gameevent.PositionSource;
import net.minecraft.world.phys.Vec3;
import tech.jarno.shepherdsdelight.ModContent;
import tech.jarno.shepherdsdelight.Weather;
import tech.jarno.shepherdsdelight.recipe.WeatheringRecipe;

/** Holds up to four pieces of food and turns them into something else when the right weather hits them. */
public class WeatherRackBlockEntity extends BlockEntity implements WorldlyContainer, GameEventListener.Holder<WeatherRackBlockEntity.LightningListener> {
    public static final int SLOTS = 4;
    /** Lightning this close cooks the food on the rack. */
    public static final int LIGHTNING_RADIUS = 4;
    /** The weather is checked once a second, not every tick. */
    private static final int CHECK_INTERVAL = 20;
    private static final int[] ALL_SLOTS = {0, 1, 2, 3};

    private final Slot[] slots = new Slot[SLOTS];
    /** What hoppers and pipes took this tick, because some of them put it back if they turn out to have no room. */
    private final Slot[] taken = new Slot[SLOTS];
    private long takenAt;
    private final LightningListener lightningListener = new LightningListener();

    public WeatherRackBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.WEATHER_RACK_ENTITY.get(), pos, state);
        clearSlots();
    }

    private static class Slot {
        private ItemStack stack = ItemStack.EMPTY;
        /** What's in the stack. Pipes may empty the stack itself, and then this still knows. */
        private Item item = Items.AIR;
        /** The weather that {@link #progress} was made in. Progress pauses in other weather. */
        private Weather weather;
        private int progress;
        private boolean finished;

        private void hold(ItemStack stack) {
            this.stack = stack;
            this.item = stack.getItem();
        }
    }

    /** Where the food in a slot lies, relative to the block's corner. */
    public static Vec3 slotOffset(int slot) {
        return new Vec3(slot % 2 == 0 ? 0.29 : 0.71, 0.58, slot < 2 ? 0.29 : 0.71);
    }

    // --- Weathering ---

    static void serverTick(Level level, BlockPos pos, BlockState state, WeatherRackBlockEntity rack) {
        if ((level.getGameTime() + pos.asLong()) % CHECK_INTERVAL != 0 || rack.isEmpty()) {
            return;
        }
        Weather weather = Weather.at(level, pos);
        if (weather != null) {
            rack.weather(level, weather, CHECK_INTERVAL);
        }
    }

    private void weather(Level level, Weather weather, int ticks) {
        boolean anyFinished = false;
        for (Slot slot : this.slots) {
            Optional<WeatheringRecipe> recipe = WeatheringRecipe.find(level, slot.stack, weather);
            if (recipe.isEmpty()) {
                continue;
            }
            if (slot.weather != weather) {
                slot.weather = weather;
                slot.progress = 0;
            }
            slot.progress += ticks;
            setChanged();
            if (slot.progress >= recipe.get().time()) {
                finish(slot, recipe.get());
                anyFinished = true;
            }
        }
        if (anyFinished) {
            level.playSound(null, this.worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0F, 1.2F);
            sync();
        }
    }

    /** Hears lightning strike nearby. The game itself keeps track of listeners like this one, the same way it does for sculk sensors. */
    public final class LightningListener implements GameEventListener {
        private final PositionSource source = new BlockPositionSource(WeatherRackBlockEntity.this.worldPosition);

        @Override
        public PositionSource getListenerSource() {
            return this.source;
        }

        /** Minecraft 1.20.1 measures from the middle of the rack to the exact spot of the strike, so this has to be a bit more. */
        @Override
        public int getListenerRadius() {
            return LIGHTNING_RADIUS + 1;
        }

        @Override
        public boolean handleGameEvent(ServerLevel level, GameEvent event, GameEvent.Context context, Vec3 at) {
            return event == GameEvent.LIGHTNING_STRIKE
                    && BlockPos.containing(at).distSqr(WeatherRackBlockEntity.this.worldPosition) <= LIGHTNING_RADIUS * LIGHTNING_RADIUS
                    && onLightningStrike(level);
        }
    }

    @Override
    public LightningListener getListener() {
        return this.lightningListener;
    }

    public boolean onLightningStrike(ServerLevel level) {
        if (!level.canSeeSky(this.worldPosition.above())) {
            return false;
        }
        boolean anyFinished = false;
        for (int i = 0; i < SLOTS; i++) {
            Optional<WeatheringRecipe> recipe = WeatheringRecipe.find(level, this.slots[i].stack, Weather.LIGHTNING);
            if (recipe.isPresent()) {
                finish(this.slots[i], recipe.get());
                anyFinished = true;
                Vec3 at = Vec3.atLowerCornerOf(this.worldPosition).add(slotOffset(i));
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 0.1, at.z, 12, 0.1, 0.1, 0.1, 0.15);
            }
        }
        if (anyFinished) {
            level.playSound(null, this.worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 1.4F);
            sync();
        }
        return anyFinished;
    }

    private static void finish(Slot slot, WeatheringRecipe recipe) {
        slot.hold(recipe.result().copy());
        slot.weather = null;
        slot.progress = 0;
        slot.finished = true;
    }

    public boolean isWeathering(int slot, Weather weather) {
        return this.level != null && WeatheringRecipe.find(this.level, this.slots[slot].stack, weather).isPresent();
    }

    // --- Placing and taking food ---

    private boolean hasRoom() {
        for (Slot slot : this.slots) {
            if (slot.stack.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** Whether there's room, and some kind of weather does something to this item. */
    public boolean canPlace(ItemStack stack) {
        return this.level != null && hasRoom() && WeatheringRecipe.isIngredient(this.level, stack);
    }

    /** Puts one item in the first free slot. Check {@link #canPlace} first. */
    public void place(ItemStack stack) {
        for (int i = 0; i < SLOTS; i++) {
            if (this.slots[i].stack.isEmpty()) {
                this.slots[i] = new Slot();
                this.slots[i].hold(stack);
                sync();
                return;
            }
        }
    }

    /** Takes off everything that's finished or, if nothing is, the last piece of food on the rack. */
    public List<ItemStack> collect() {
        List<ItemStack> taken = new ArrayList<>();
        for (int i = 0; i < SLOTS; i++) {
            if (this.slots[i].finished) {
                taken.add(this.slots[i].stack);
                this.slots[i] = new Slot();
            }
        }
        for (int i = SLOTS - 1; i >= 0 && taken.isEmpty(); i--) {
            if (!this.slots[i].stack.isEmpty()) {
                taken.add(this.slots[i].stack);
                this.slots[i] = new Slot();
            }
        }
        sync();
        return taken;
    }

    @Override
    public ItemStack getItem(int slot) {
        return this.slots[slot].stack;
    }

    @Override
    public boolean isEmpty() {
        for (Slot slot : this.slots) {
            if (!slot.stack.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void clearContent() {
        clearSlots();
        sync();
    }

    private void clearSlots() {
        for (int i = 0; i < SLOTS; i++) {
            this.slots[i] = new Slot();
        }
    }

    /** How many pieces are done, for comparators. */
    public int countFinished() {
        int finished = 0;
        for (Slot slot : this.slots) {
            if (slot.finished) {
                finished++;
            }
        }
        return finished;
    }

    // --- Hoppers ---

    @Override
    public int getContainerSize() {
        return SLOTS;
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return ALL_SLOTS;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return this.level != null && this.slots[slot].stack.isEmpty() && WeatheringRecipe.isIngredient(this.level, stack);
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        return canPlaceItem(slot, stack);
    }

    /** Food that isn't done yet stays on the rack. */
    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return this.slots[slot].finished;
    }

    /** A hopper without room would otherwise take the food and put it back every tick. */
    @Override
    public boolean canTakeItem(Container target, int slot, ItemStack stack) {
        return target.hasAnyMatching(held -> held.isEmpty() || held.getCount() < held.getMaxStackSize() && ItemStack.isSameItemSameTags(held, stack));
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        ItemStack stack = this.slots[slot].stack;
        ItemStack removed = stack.split(count);
        setItem(slot, stack);
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack stack = this.slots[slot].stack;
        this.slots[slot] = new Slot();
        return stack;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        long now = this.level == null ? 0 : this.level.getGameTime();
        if (now != this.takenAt) {
            Arrays.fill(this.taken, null);
            this.takenAt = now;
        }
        Slot old = this.slots[slot];
        if (stack.isEmpty()) {
            if (old.finished) {
                this.taken[slot] = old;
            }
            this.slots[slot] = new Slot();
        } else {
            if (stack.getCount() > getMaxStackSize()) {
                stack.setCount(getMaxStackSize());
            }
            Slot before = old.stack.isEmpty() && this.taken[slot] != null ? this.taken[slot] : old;
            Slot placed = before.item == stack.getItem() ? before : new Slot();
            placed.hold(stack);
            this.slots[slot] = placed;
            this.taken[slot] = null;
        }
        sync();
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    // --- Saving and syncing ---

    private void sync() {
        setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        ListTag list = new ListTag();
        for (int i = 0; i < SLOTS; i++) {
            Slot slot = this.slots[i];
            if (slot.stack.isEmpty()) {
                continue;
            }
            CompoundTag saved = new CompoundTag();
            saved.putByte("Slot", (byte) i);
            saved.put("Item", slot.stack.save(new CompoundTag()));
            if (slot.weather != null) {
                saved.putString("Weather", slot.weather.getSerializedName());
                saved.putInt("Progress", slot.progress);
            }
            saved.putBoolean("Finished", slot.finished);
            list.add(saved);
        }
        tag.put("Slots", list);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        clearSlots();
        ListTag list = tag.getList("Slots", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag saved = list.getCompound(i);
            int index = saved.getByte("Slot");
            if (index < 0 || index >= SLOTS) {
                continue;
            }
            Slot slot = this.slots[index];
            slot.hold(ItemStack.of(saved.getCompound("Item")));
            slot.weather = Weather.byName(saved.getString("Weather"));
            slot.progress = saved.getInt("Progress");
            slot.finished = saved.getBoolean("Finished");
        }
    }
}

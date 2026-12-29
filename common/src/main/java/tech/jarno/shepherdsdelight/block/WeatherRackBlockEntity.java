package tech.jarno.shepherdsdelight.block;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Clearable;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.BlockPositionSource;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.GameEventListener;
import net.minecraft.world.level.gameevent.PositionSource;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import tech.jarno.shepherdsdelight.ModContent;
import tech.jarno.shepherdsdelight.Weather;
import tech.jarno.shepherdsdelight.recipe.WeatheringRecipe;

/** Holds up to four pieces of food and turns them into something else when the right weather hits them. */
public class WeatherRackBlockEntity extends SyncedBlockEntity implements Clearable, GameEventListener.Provider<WeatherRackBlockEntity.LightningListener> {
    public static final int SLOTS = 4;
    /** Lightning this close cooks the food on the rack. */
    public static final int LIGHTNING_RADIUS = 4;
    /** The weather is checked once a second, not every tick. */
    private static final int CHECK_INTERVAL = 20;

    private final Slot[] slots = new Slot[SLOTS];
    private final LightningListener lightningListener = new LightningListener();

    public WeatherRackBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.WEATHER_RACK_ENTITY.get(), pos, state);
        clearSlots();
    }

    private static class Slot {
        private ItemStack stack = ItemStack.EMPTY;
        /** The weather that {@link #progress} was made in. Progress pauses in other weather. */
        private Weather weather;
        private int progress;
        private boolean finished;
        /** One bit for each {@link Weather} that does something to this food. The client shows particles by it. */
        private byte affectedBy;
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
            rack.weather((ServerLevel) level, weather, CHECK_INTERVAL);
        }
    }

    private void weather(ServerLevel level, Weather weather, int ticks) {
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
                finish(level, slot, recipe.get());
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

        @Override
        public int getListenerRadius() {
            return LIGHTNING_RADIUS;
        }

        @Override
        public boolean handleGameEvent(ServerLevel level, Holder<GameEvent> event, GameEvent.Context context, Vec3 at) {
            return event.is(GameEvent.LIGHTNING_STRIKE.key()) && onLightningStrike(level);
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
                finish(level, this.slots[i], recipe.get());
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

    private static void finish(ServerLevel level, Slot slot, WeatheringRecipe recipe) {
        slot.stack = recipe.result().create();
        slot.weather = null;
        slot.progress = 0;
        slot.finished = true;
        slot.affectedBy = WeatheringRecipe.affectedBy(level, slot.stack);
    }

    public boolean isWeathering(int slot, Weather weather) {
        return (this.slots[slot].affectedBy & 1 << weather.ordinal()) != 0;
    }

    // --- Placing and taking food ---

    public boolean hasRoom() {
        for (Slot slot : this.slots) {
            if (slot.stack.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** Whether there's room, and some kind of weather does something to this item. */
    public boolean canPlace(ServerLevel level, ItemStack stack) {
        return hasRoom() && WeatheringRecipe.affectedBy(level, stack) != 0;
    }

    /** Puts one item in the first free slot. Check {@link #canPlace} first. */
    public void place(ServerLevel level, ItemStack stack) {
        for (int i = 0; i < SLOTS; i++) {
            if (this.slots[i].stack.isEmpty()) {
                this.slots[i] = new Slot();
                this.slots[i].stack = stack;
                this.slots[i].affectedBy = WeatheringRecipe.affectedBy(level, stack);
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

    public ItemStack getItem(int slot) {
        return this.slots[slot].stack;
    }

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

    /** Called when the rack is broken or replaced. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        NonNullList<ItemStack> food = NonNullList.create();
        for (Slot slot : this.slots) {
            food.add(slot.stack);
        }
        Containers.dropContents(this.level, pos, food);
        clearSlots();
    }

    // --- Saving and syncing ---

    private void sync() {
        setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ValueOutput.ValueOutputList list = output.childrenList("Slots");
        for (int i = 0; i < SLOTS; i++) {
            Slot slot = this.slots[i];
            if (slot.stack.isEmpty()) {
                continue;
            }
            ValueOutput saved = list.addChild();
            saved.putByte("Slot", (byte) i);
            saved.store("Item", ItemStack.CODEC, slot.stack);
            if (slot.weather != null) {
                saved.putString("Weather", slot.weather.getSerializedName());
                saved.putInt("Progress", slot.progress);
            }
            saved.putBoolean("Finished", slot.finished);
            saved.putByte("AffectedBy", slot.affectedBy);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        clearSlots();
        for (ValueInput saved : input.childrenListOrEmpty("Slots")) {
            int index = saved.getByteOr("Slot", (byte) -1);
            if (index < 0 || index >= SLOTS) {
                continue;
            }
            Slot slot = this.slots[index];
            slot.stack = saved.read("Item", ItemStack.CODEC).orElse(ItemStack.EMPTY);
            slot.weather = Weather.byName(saved.getStringOr("Weather", ""));
            slot.progress = saved.getIntOr("Progress", 0);
            slot.finished = saved.getBooleanOr("Finished", false);
            slot.affectedBy = saved.getByteOr("AffectedBy", (byte) 0);
        }
    }
}

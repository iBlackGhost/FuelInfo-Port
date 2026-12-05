package me.luligabi.fuelinfo.hook;

import com.mojang.datafixers.util.Pair;
import me.luligabi.fuelinfo.FuelInfo;
import me.luligabi.fuelinfo.mixin.AbstractContainerScreenAccessor;
import me.luligabi.fuelinfo.mixin.AbstractFurnaceMenuAccessor;
import me.luligabi.fuelinfo.util.TimerUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractFurnaceScreen;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.RecipeBookType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.level.storage.loot.predicates.LootPredicates;
import net.minecraft.world.level.storage.loot.providers.number.ints.Absolute;
import net.minecraft.world.level.storage.loot.providers.number.ints.Average;
import net.minecraft.world.level.storage.loot.providers.number.ints.ConditionalValue;
import net.minecraft.world.level.storage.loot.providers.number.ints.ConstantValue;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProvider;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import net.minecraft.world.level.storage.loot.providers.number.ints.Difference;
import net.minecraft.world.level.storage.loot.providers.number.ints.FloorModulus;
import net.minecraft.world.level.storage.loot.providers.number.ints.FloorQuotient;
import net.minecraft.world.level.storage.loot.providers.number.ints.Maximum;
import net.minecraft.world.level.storage.loot.providers.number.ints.Minimum;
import net.minecraft.world.level.storage.loot.providers.number.ints.Modulus;
import net.minecraft.world.level.storage.loot.providers.number.ints.Negate;
import net.minecraft.world.level.storage.loot.providers.number.ints.Product;
import net.minecraft.world.level.storage.loot.providers.number.ints.Quotient;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;
import net.minecraft.world.level.storage.loot.providers.number.ints.Sum;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class AbstractFurnaceMenuHook {


    private static final List<Component> COMPONENTS = new ArrayList<>();

    public static void render(AbstractFurnaceScreen<AbstractFurnaceMenu> screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        AbstractFurnaceMenu menu = screen.getMenu();
        ContainerData data = ((AbstractFurnaceMenuAccessor) menu).getData();
        int x = ((AbstractContainerScreenAccessor) screen).getX();
        int y = ((AbstractContainerScreenAccessor) screen).getY();

        if((mouseX >= x + 56 && mouseX <= x + 72) && (mouseY >= y + 35 && mouseY <= y + 50)) {
            addFuelData(menu, data, FuelInfo.CONFIG.furnace.flame.showFuelData);
            addTimer(menu, data, FuelInfo.CONFIG.furnace.flame.showTimer);
            if(!COMPONENTS.isEmpty()) {
                graphics.setComponentTooltipForNextFrame(Minecraft.getInstance().font, COMPONENTS, mouseX, mouseY);
                COMPONENTS.clear();
            }
        }
        if((mouseX >= x + 80 && mouseX <= x + 102) && (mouseY >= y + 35 && mouseY <= y + 50)) {
            addFuelData(menu, data, FuelInfo.CONFIG.furnace.progressArrow.showFuelData);
            addTimer(menu, data, FuelInfo.CONFIG.furnace.progressArrow.showTimer);
            if(!COMPONENTS.isEmpty()) {
                graphics.setComponentTooltipForNextFrame(Minecraft.getInstance().font, COMPONENTS, mouseX, mouseY);
                COMPONENTS.clear();
            }
        }
    }

    private static void addFuelData(AbstractFurnaceMenu menu, ContainerData data, boolean canAdd) {
        if(!canAdd) return;

        // Get how many fuel ticks there are within already consumed items
        int consumedFuelTicks = data.get(0);

        // Add +1 item to the count if the furnace is burning still,
        // accounting the item that is currently being smelted
        if(menu.isLit()) {
            consumedFuelTicks += isSpecialFurnace(menu) ? 100 : 200;
        }

        // Get how many burning ticks there are within items in the fuel slot, but that haven't been consumed yet
        int toBeConsumedFuelTicks = 0;

        ItemStack fuelStack = menu.getSlot(1).getItem();
        toBeConsumedFuelTicks += getBurnDuration(fuelStack) * fuelStack.getCount();


        // Account for the fact special furnaces (i.e. Blast Furnace
        // and Smoker on vanilla) smelts stuff twice as fast
        if(isSpecialFurnace(menu)) {
            consumedFuelTicks /= 100;
        } else {
            consumedFuelTicks /= 200;
        }
        // Combine fuel ticks
        int i = (consumedFuelTicks) + (toBeConsumedFuelTicks / 200);
        if(i <= 0) return;
        Component fuelText;
        if(!Minecraft.getInstance().hasShiftDown()) {
            int stacks = i / 64;
            int items = i % 64;

            if(stacks > 0) {
                if(items > 0) {
                    fuelText = Component.translatable("message.fuelinfo.furnace.both", stacks, items);
                } else {
                    fuelText = Component.translatable("message.fuelinfo.furnace.stacks", stacks);
                }
            } else {
                fuelText = Component.translatable("message.fuelinfo.furnace.items", items);
            }
        } else { // Shift-action: Don't show stacks
            fuelText = Component.translatable("message.fuelinfo.furnace.items", i);
        }
        COMPONENTS.add(fuelText);
    }

    private static void addTimer(AbstractFurnaceMenu menu, ContainerData data, boolean canAdd) {
        if(!canAdd) return;

        Component timeText;
        ItemStack inputStack = menu.getSlot(0).getItem();

        if(inputStack.isEmpty()) return;
        float tickrate = ((AbstractFurnaceMenuAccessor) menu).getLevel().tickRateManager().tickrate();

        float currentStackTime = (data.get(3) - data.get(2));
        float remainingStacksTime = (data.get(3) * (inputStack.getCount() - 1));
        float totalRequiredTicks = currentStackTime + remainingStacksTime;

        ItemStack fuelStack = menu.getSlot(1).getItem();
        int fuelTicksInSlot = getBurnDuration(fuelStack) * fuelStack.getCount();
        if (isSpecialFurnace(menu)) {
            fuelTicksInSlot /= 2;
        }
        float availableFuelTicks = data.get(0) + fuelTicksInSlot;
        float effectiveTotalTicks = Math.min(totalRequiredTicks, availableFuelTicks);
        float effectiveCurrentTicks = Math.min(currentStackTime, availableFuelTicks);

        int time = Math.round(effectiveTotalTicks / tickrate);

        boolean isIndividualTime = Minecraft.getInstance().hasShiftDown();
        Pair<String, String> timePair = TimerUtil.getTime(isIndividualTime ? Math.round(effectiveCurrentTicks / tickrate) : time);

        timeText = Component.translatable(
            "message.fuelinfo.timer" + (isIndividualTime ? ".current" : ""),
            timePair.getFirst(), timePair.getSecond()
        );
        COMPONENTS.add(timeText);
    }

    // TODO: Investigate if there's better way to determine this on Neoforge
    private static boolean isSpecialFurnace(AbstractFurnaceMenu menu) {
        return menu.getRecipeBookType() != RecipeBookType.FURNACE;
    }

    private static HolderLookup.RegistryLookup<ContextIntProvider> vanillaContextIntProviders;

    private static int getBurnDuration(ItemStack fuelStack) {
        CookingFuel fuel = fuelStack.get(DataComponents.COOKING_FUEL);
        if (fuel == null) {
            return 0;
        }
        return switch (fuel.burnTime()) {
            case ResolvableInt.Constant(int value) -> value;
            case ResolvableInt.Reference(ResourceKey<ContextIntProvider> key) -> resolveContextInt(key);
        };
    }

    private static int resolveContextInt(ResourceKey<ContextIntProvider> key) {
        Optional<Holder.Reference<ContextIntProvider>> holder = Optional.empty();
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        if (server != null) {
            holder = server.reloadableRegistries().lookup()
                .lookup(Registries.CONTEXT_INT_PROVIDER)
                .flatMap(reg -> reg.get(key));
        }
        if (holder.isEmpty()) {
            // Dedicated servers do not sync RELOADABLE_REGISTRIES to the client; fall back to vanilla definitions.
            if (vanillaContextIntProviders == null && Minecraft.getInstance().level != null) {
                HolderLookup.Provider fallback = new RegistrySetBuilder()
                    .add(Registries.PREDICATE, LootPredicates::bootstrap)
                    .add(Registries.CONTEXT_INT_PROVIDER, ContextIntProviders::bootstrap)
                    .build(Minecraft.getInstance().level.registryAccess());
                vanillaContextIntProviders = fallback.lookup(Registries.CONTEXT_INT_PROVIDER).orElse(null);
            }
            if (vanillaContextIntProviders != null) {
                holder = vanillaContextIntProviders.get(key);
            }
        }
        return holder.map(ref -> evaluateBaseContextInt(ref.value())).orElse(0);
    }

    private static int evaluateBaseContextInt(ContextIntProvider provider) {
        return switch (provider) {
            case ConstantValue(int value) -> value;
            case Quotient(Holder<ContextIntProvider> left, Holder<ContextIntProvider> right) -> {
                int divisor = evaluateBaseContextInt(right.value());
                yield divisor != 0 ? evaluateBaseContextInt(left.value()) / divisor : 0;
            }
            case FloorQuotient(Holder<ContextIntProvider> left, Holder<ContextIntProvider> right) -> {
                int divisor = evaluateBaseContextInt(right.value());
                yield divisor != 0 ? Math.floorDiv(evaluateBaseContextInt(left.value()), divisor) : 0;
            }
            case Difference(Holder<ContextIntProvider> left, Holder<ContextIntProvider> right) ->
                evaluateBaseContextInt(left.value()) - evaluateBaseContextInt(right.value());
            case Negate(Holder<ContextIntProvider> input) -> -evaluateBaseContextInt(input.value());
            case ConditionalValue(var ignoredCondition, Holder<ContextIntProvider> ignoredOnTrue, Holder<ContextIntProvider> onFalse) ->
                // Evaluate the normal-furnace branch so toBeConsumedFuelTicks stays in base 200-tick-per-item units.
                evaluateBaseContextInt(onFalse.value());
            case Absolute(Holder<ContextIntProvider> input) -> Math.abs(evaluateBaseContextInt(input.value()));
            case Modulus(Holder<ContextIntProvider> left, Holder<ContextIntProvider> right) -> {
                int divisor = evaluateBaseContextInt(right.value());
                yield divisor != 0 ? evaluateBaseContextInt(left.value()) % divisor : 0;
            }
            case FloorModulus(Holder<ContextIntProvider> left, Holder<ContextIntProvider> right) -> {
                int divisor = evaluateBaseContextInt(right.value());
                yield divisor != 0 ? Math.floorMod(evaluateBaseContextInt(left.value()), divisor) : 0;
            }
            case Product(var inputs) -> {
                int product = 1;
                for (Holder<ContextIntProvider> h : inputs) {
                    product *= evaluateBaseContextInt(h.value());
                }
                yield product;
            }
            case Sum(var inputs) -> {
                int sum = 0;
                for (Holder<ContextIntProvider> h : inputs) {
                    sum += evaluateBaseContextInt(h.value());
                }
                yield sum;
            }
            case Average(var inputs) -> {
                if (inputs.size() == 0) yield 0;
                long sum = 0;
                for (Holder<ContextIntProvider> h : inputs) {
                    sum += evaluateBaseContextInt(h.value());
                }
                yield (int) (sum / inputs.size());
            }
            case Minimum(var inputs) -> {
                int min = Integer.MAX_VALUE;
                boolean any = false;
                for (Holder<ContextIntProvider> h : inputs) {
                    min = Math.min(min, evaluateBaseContextInt(h.value()));
                    any = true;
                }
                yield any ? min : 0;
            }
            case Maximum(var inputs) -> {
                int max = Integer.MIN_VALUE;
                boolean any = false;
                for (Holder<ContextIntProvider> h : inputs) {
                    max = Math.max(max, evaluateBaseContextInt(h.value()));
                    any = true;
                }
                yield any ? max : 0;
            }
            default -> 0;
        };
    }

}
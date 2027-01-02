package com.mcmodders.bakersbounty.dough;

import com.mcmodders.foodways.DishText;
import com.mcmodders.bakersbounty.registry.ModDataComponents;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.FastColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;

/**
 * Which grains dough or bread is made of, and in what proportion. Kept in the smallest numbers, so that the same blend
 * stacks however much was made of it. Everything the grains decide is averaged.
 */
public record Blend(Map<Grain, Integer> parts) {

    /** What anything that doesn't say otherwise is made of. */
    public static final Blend WHEAT = of(List.of(Grain.WHEAT));

    public static final Codec<Blend> CODEC = Codec.unboundedMap(Grain.CODEC, ExtraCodecs.POSITIVE_INT)
            .validate(parts -> parts.isEmpty() ? DataResult.error(() -> "No grain in the blend") : DataResult.success(parts))
            .xmap(Blend::new, Blend::parts);

    public Blend {
        int divisor = parts.values().stream().reduce(0, Blend::greatestCommonDivisor);
        Map<Grain, Integer> reduced = new EnumMap<>(Grain.class);
        parts.forEach((grain, count) -> reduced.put(grain, count / divisor));
        parts = Collections.unmodifiableMap(reduced);
    }

    private static int greatestCommonDivisor(int a, int b) {
        return b == 0 ? a : greatestCommonDivisor(b, a % b);
    }

    /** Equal amounts of each of these. */
    public static Blend of(Collection<Grain> grains) {
        Map<Grain, Integer> parts = new EnumMap<>(Grain.class);
        grains.forEach(grain -> parts.merge(grain, 1, Integer::sum));
        return new Blend(parts);
    }

    /** What this dough or bread is made of. */
    public static Blend of(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.GRAINS.get(), WHEAT);
    }

    public void applyTo(ItemStack stack) {
        if (equals(WHEAT)) {
            stack.remove(ModDataComponents.GRAINS.get());
        } else {
            stack.set(ModDataComponents.GRAINS.get(), this);
        }
    }

    /** The grains in it, the one there is most of first. */
    public List<Grain> getGrains() {
        return parts.keySet().stream().sorted(Comparator.comparingInt(grain -> -parts.get(grain))).toList();
    }

    /** The flour of each grain in it. */
    public List<Item> getFlours() {
        return getGrains().stream().map(Grain::getFlour).toList();
    }

    private int getTotal() {
        return parts.values().stream().mapToInt(Integer::intValue).sum();
    }

    public float average(ToDoubleFunction<Grain> property) {
        return (float) (parts.entrySet().stream()
                .mapToDouble(part -> property.applyAsDouble(part.getKey()) * part.getValue()).sum() / getTotal());
    }

    /** At least half of the flour has to have gluten (Benji's rule). */
    public boolean holdsTogether() {
        return average(grain -> grain.hasGluten() ? 1 : 0) >= 0.5F;
    }

    public int getKneads() {
        return Math.round(average(Grain::getKneads));
    }

    public float getRiseTicks() {
        return average(Grain::getRiseTicks);
    }

    public float getLift() {
        return average(Grain::getLift);
    }

    public float getSoftness() {
        return average(Grain::getSoftness);
    }

    public int getColor() {
        return FastColor.ARGB32.color(255, Math.round(average(grain -> FastColor.ARGB32.red(grain.getColor()))),
                Math.round(average(grain -> FastColor.ARGB32.green(grain.getColor()))),
                Math.round(average(grain -> FastColor.ARGB32.blue(grain.getColor()))));
    }

    /** As in the name of bread, such as "Wheat and Einkorn". */
    public Component getName() {
        return DishText.listNames(getGrains().stream().map(Grain::getName).toList());
    }

    /** With how much there is of each, such as "Wheat 3/4, Einkorn 1/4". */
    public Component describe() {
        List<Grain> grains = getGrains();
        if (grains.size() == 1) {
            return grains.getFirst().getName();
        }
        MutableComponent text = Component.empty();
        for (Grain grain : grains) {
            text.append(text.getSiblings().isEmpty() ? "" : ", ")
                    .append(Component.translatable("blend.bakersbounty.part", grain.getName(), parts.get(grain), getTotal()));
        }
        return text;
    }
}

package com.mcmodders.foodways;

import com.mcmodders.foodways.breeding.Strain;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/** The ingredients of a food, in the order they went in. */
public record Dish(List<Ingredient> ingredients) {

    public static final int MAX_INGREDIENTS = 6;

    /**
     * Kept as an id, so that food survives the removal of the mod an ingredient came from.
     *
     * @param inDish  how it differs from others of its kind, if it does
     * @param variety the name of its variety, if a player gave it one
     * @param mixedIn what is in it, for something that was made before it went in, such as a dumpling
     */
    public record Ingredient(ResourceLocation id, Optional<InDish> inDish, Optional<String> variety, List<Ingredient> mixedIn) {

        // What is mixed in can't have something mixed in itself
        private static final Codec<Ingredient> MIXED_IN_CODEC = orJustId(RecordCodecBuilder.create(instance -> instance.group(
                ResourceLocation.CODEC.fieldOf("id").forGetter(Ingredient::id),
                InDish.CODEC.optionalFieldOf("in_dish").forGetter(Ingredient::inDish),
                Codec.STRING.optionalFieldOf("variety").forGetter(Ingredient::variety)
        ).apply(instance, Ingredient::new)));

        /** Usually just the id. */
        public static final Codec<Ingredient> CODEC = orJustId(RecordCodecBuilder.create(instance -> instance.group(
                ResourceLocation.CODEC.fieldOf("id").forGetter(Ingredient::id),
                InDish.CODEC.optionalFieldOf("in_dish").forGetter(Ingredient::inDish),
                Codec.STRING.optionalFieldOf("variety").forGetter(Ingredient::variety),
                MIXED_IN_CODEC.sizeLimitedListOf(MAX_INGREDIENTS).optionalFieldOf("mixed_in", List.of()).forGetter(Ingredient::mixedIn)
        ).apply(instance, Ingredient::new)));

        private static final StreamCodec<ByteBuf, Ingredient> MIXED_IN_STREAM_CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, Ingredient::id,
                ByteBufCodecs.optional(InDish.STREAM_CODEC), Ingredient::inDish,
                ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8), Ingredient::variety,
                Ingredient::new);

        public static final StreamCodec<ByteBuf, Ingredient> STREAM_CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, Ingredient::id,
                ByteBufCodecs.optional(InDish.STREAM_CODEC), Ingredient::inDish,
                ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8), Ingredient::variety,
                MIXED_IN_STREAM_CODEC.apply(ByteBufCodecs.list(MAX_INGREDIENTS)), Ingredient::mixedIn,
                Ingredient::new);

        public Ingredient {
            mixedIn = List.copyOf(mixedIn);
        }

        public Ingredient(ResourceLocation id, Optional<InDish> inDish, Optional<String> variety) {
            this(id, inDish, variety, List.of());
        }

        /** One like any other of its kind. */
        public Ingredient(ResourceLocation id) {
            this(id, Optional.empty(), Optional.empty());
        }

        private static Codec<Ingredient> orJustId(Codec<Ingredient> full) {
            return Codec.either(ResourceLocation.CODEC, full).xmap(either -> either.map(Ingredient::new, ingredient -> ingredient),
                    ingredient -> ingredient.equals(new Ingredient(ingredient.id)) ? Either.left(ingredient.id) : Either.right(ingredient));
        }

        public static Ingredient of(Item item) {
            return new Ingredient(BuiltInRegistries.ITEM.getKey(item));
        }

        /** Chopped or whole, it is the same in a dish. */
        public static Ingredient of(ItemStack stack) {
            return new Ingredient(BuiltInRegistries.ITEM.getKey(ChoppedItem.getWhole(stack)),
                    Optional.ofNullable(stack.get(Foodways.IN_DISH)),
                    Optional.ofNullable(Strain.of(stack)).map(strain -> strain.looks().name()).filter(name -> !name.isEmpty()));
        }

        /** What is mixed into it other than its base, such as the flour of a dumpling. */
        public List<Ingredient> additions() {
            return mixedIn.stream().filter(mixed -> mixed.item().map(FoodIngredient::get)
                    .filter(kind -> kind.part() == Part.BASE).isEmpty()).toList();
        }

        /** Empty if its mod is gone. */
        public Optional<Item> item() {
            return BuiltInRegistries.ITEM.getOptional(id);
        }
    }

    public static final Codec<Dish> CODEC =
            Ingredient.CODEC.sizeLimitedListOf(MAX_INGREDIENTS).xmap(Dish::new, Dish::ingredients);
    public static final StreamCodec<ByteBuf, Dish> STREAM_CODEC =
            Ingredient.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_INGREDIENTS)).map(Dish::new, Dish::ingredients);

    public Dish {
        ingredients = List.copyOf(ingredients);
    }

    public static Dish of(List<Item> items) {
        return new Dish(items.stream().map(Ingredient::of).toList());
    }

    public Dish with(Ingredient ingredient) {
        List<Ingredient> all = new ArrayList<>(ingredients);
        all.add(ingredient);
        return new Dish(all);
    }

    public Dish with(Item item) {
        return with(Ingredient.of(item));
    }

    /** Only what was added to the flour and starter it is made of. */
    public Dish withoutBase() {
        return new Dish(ingredients.stream().filter(ingredient -> ingredient.item().map(FoodIngredient::get)
                .filter(kind -> kind.part() == Part.BASE).isEmpty()).toList());
    }

    /** The ingredients that still exist. */
    public List<Item> items() {
        return ingredients.stream().flatMap(ingredient -> ingredient.item().stream()).toList();
    }

    /** How strong each flavor is, strongest first. On a tie, the one that went in first leads. */
    public Map<Flavor, Integer> flavors() {
        Map<Flavor, Integer> counted = new LinkedHashMap<>();
        List<Ingredient> tasted = ingredients.stream()
                .flatMap(ingredient -> Stream.concat(Stream.of(ingredient), ingredient.mixedIn.stream())).toList();
        for (Ingredient ingredient : tasted) {
            FoodIngredient kind = ingredient.item().map(FoodIngredient::get).orElse(null);
            if (kind == null) {
                continue;
            }
            int dots = ingredient.inDish.map(InDish::dots).orElse(kind.dots());
            if (dots > 0) {
                kind.flavor().ifPresent(flavor -> counted.merge(flavor, dots, Integer::sum));
            }
            ingredient.inDish.flatMap(InDish::secondFlavor).or(kind::secondFlavor).ifPresent(flavor -> counted.merge(flavor, 1, Integer::sum));
        }

        // The sort is stable, which settles ties
        List<Flavor> order = new ArrayList<>(counted.keySet());
        order.sort((a, b) -> counted.get(b) - counted.get(a));
        Map<Flavor, Integer> flavors = new LinkedHashMap<>();
        order.forEach(flavor -> flavors.put(flavor, counted.get(flavor)));
        return flavors;
    }

    /** The parts of a meal it covers. */
    public Set<Part> parts() {
        Set<Part> parts = EnumSet.noneOf(Part.class);
        for (Item item : items()) {
            FoodIngredient kind = FoodIngredient.get(item);
            if (kind != null) {
                parts.add(kind.part());
            }
        }
        return parts;
    }
}

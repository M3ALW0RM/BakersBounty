package com.mcmodders.foodways.client;

import com.mcmodders.foodways.Dish;
import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.stew.StewItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.FastColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** The colors an ingredient has inside a dish, taken from its icon. That way every mod's ingredients work without extra art. */
@EventBusSubscriber(modid = Foodways.MODID, value = Dist.CLIENT)
public class IngredientColors {

    /** How many shades each ingredient has. */
    public static final int SHADES = 4;

    /** For an ingredient with a color of its own. */
    private static final int[] OWN_SHADES = {0xFFFFFFFF, 0xFFE4E4E4, 0xFFC8C8C8, 0xFFF0F0F0};

    private static final int PLAIN_STEW = 0xFFCD8C6F;
    private static final float OWN_COLOR_SHARE = 3;

    private static final Map<Item, int[]> CACHE = new ConcurrentHashMap<>();

    @SubscribeEvent
    public static void onModelsReloaded(ModelEvent.BakingCompleted event) {
        CACHE.clear();
    }

    /** One of the ingredient's shades, as opaque ARGB. The first is the most typical. */
    public static int get(Item item, int shade) {
        return CACHE.computeIfAbsent(item, IngredientColors::pick)[Math.floorMod(shade, SHADES)];
    }

    /** The same for an ingredient in a dish, which can have a color of its own. */
    public static int get(Dish.Ingredient ingredient, int shade) {
        return ingredient.inDish()
                .map(own -> FastColor.ARGB32.multiply(FastColor.ARGB32.opaque(own.color()), OWN_SHADES[Math.floorMod(shade, SHADES)]))
                .orElseGet(() -> ingredient.item().map(item -> get(item, shade)).orElse(0xFFFFFFFF));
    }

    /** Chopped pieces have two layers, in two shades of what they were. */
    @SubscribeEvent
    public static void registerItemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, layer) -> get(Dish.Ingredient.of(stack), layer * 2), Foodways.CHOPPED);
        event.register(IngredientColors::getStewColor, Foodways.STEW);
    }

    /** A bowl, the liquid in it, and pieces of the first and the last ingredient. */
    private static int getStewColor(ItemStack stack, int layer) {
        Dish dish = stack.get(Foodways.DISH);
        Level level = Minecraft.getInstance().level;
        if (layer == 0 || level == null) {
            return 0xFFFFFFFF;
        }
        if (dish == null || dish.ingredients().isEmpty()) {
            return PLAIN_STEW;
        }
        List<Dish.Ingredient> cooked = dish.ingredients().stream().map(ingredient -> StewItem.cook(level, ingredient)).toList();
        return layer == 1 ? blend(cooked) : get(layer == 2 ? cooked.getFirst() : cooked.getLast(), 0);
    }

    /** The color of all of these cooked together. Ones with a color of their own show the most, such as a purple chili. */
    public static int blend(List<Dish.Ingredient> ingredients) {
        float red = 0;
        float green = 0;
        float blue = 0;
        float total = 0;
        for (Dish.Ingredient ingredient : ingredients) {
            int color = get(ingredient, 0);
            float share = ingredient.inDish().isPresent() ? OWN_COLOR_SHARE : 1;
            red += FastColor.ARGB32.red(color) * share;
            green += FastColor.ARGB32.green(color) * share;
            blue += FastColor.ARGB32.blue(color) * share;
            total += share;
        }
        return total == 0 ? PLAIN_STEW : FastColor.ARGB32.color(Math.round(red / total), Math.round(green / total), Math.round(blue / total));
    }

    /** Takes shades from the more colorful half of the icon, which leaves out outlines, glass and stems. */
    private static int[] pick(Item item) {
        TextureAtlasSprite sprite = Minecraft.getInstance().getItemRenderer().getItemModelShaper()
                .getItemModel(new ItemStack(item)).getParticleIcon();
        SpriteContents contents = sprite.contents();
        List<Integer> pixels = new ArrayList<>();
        for (int x = 0; x < contents.width(); x++) {
            for (int y = 0; y < contents.height(); y++) {
                if (!contents.isTransparent(0, x, y)) {
                    int abgr = sprite.getPixelRGBA(0, x, y);
                    pixels.add(FastColor.ARGB32.color(FastColor.ABGR32.red(abgr),
                            FastColor.ABGR32.green(abgr), FastColor.ABGR32.blue(abgr)));
                }
            }
        }
        int[] shades = new int[SHADES];
        Arrays.fill(shades, 0xFFFFFFFF);
        if (!pixels.isEmpty()) {
            pixels.sort(Comparator.comparingInt(IngredientColors::colorfulness).reversed());
            for (int i = 0; i < SHADES; i++) {
                shades[i] = pixels.get(pixels.size() * (i + 1) / (2 * SHADES + 2));
            }
        }
        return shades;
    }

    private static int colorfulness(int color) {
        int red = FastColor.ARGB32.red(color);
        int green = FastColor.ARGB32.green(color);
        int blue = FastColor.ARGB32.blue(color);
        return Math.max(red, Math.max(green, blue)) - Math.min(red, Math.min(green, blue));
    }
}

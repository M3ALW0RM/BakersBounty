# Custom Item Tooltips — NeoForge 1.21.1
> Baker's Bounty (`com.mcmodders.bakersbounty`) — Reference for Claude Code

---

## Overview

There are three tooltip approaches in NeoForge 1.21.1. For Baker's Bounty, you will use all three:

| Approach | Use case |
|---|---|
| `appendHoverText` override | Static or component-read data on your own items |
| `DataComponent` + `appendHoverText` | Dynamic data (freshness, origin, who harvested) |
| `ItemTooltipEvent` | Adding lines to vanilla or third-party items |

---

## Approach 1: `appendHoverText` Override

Override in any class that extends `Item`. Called every time the player hovers the item.

```java
@Override
public void appendHoverText(
    ItemStack stack,
    Item.TooltipContext context,
    List<Component> tooltipComponents,
    TooltipFlag flag
) {
    // Static colored line
    tooltipComponents.add(
        Component.literal("Freshness: Fresh")
            .withStyle(ChatFormatting.GREEN)
    );

    // Italic gray — the "lore" look
    tooltipComponents.add(
        Component.literal("Stone-ground, Coarse grain")
            .withStyle(style -> style
                .withColor(ChatFormatting.GRAY)
                .withItalic(true)
            )
    );

    // Advanced info — only visible when player holds F3+H
    if (flag.isAdvanced()) {
        tooltipComponents.add(
            Component.literal("Milled by: Benji")
                .withStyle(ChatFormatting.DARK_GRAY)
        );
    }

    // Always call super — preserves DataComponent tooltips
    super.appendHoverText(stack, context, tooltipComponents, flag);
}
```

---

## Approach 2: DataComponent + `appendHoverText`

For dynamic per-item data (freshness timer, harvest location, baker name, special modifiers).
Store data on the `ItemStack` itself via a registered `DataComponentType`.

### Step 1 — Define the component record

```java
// FoodMetaComponent.java
public record FoodMetaComponent(
    String harvestedBy,       // player name
    long   harvestTime,       // game tick at harvest
    String origin,            // e.g. "Plains, ~200, 64, ~300"
    int    freshnessTicks,    // ticks remaining before stale
    String specialModifier    // e.g. "Sun-dried", "Frost-touched", or ""
) {
    public static final Codec<FoodMetaComponent> CODEC = RecordCodecBuilder.create(instance ->
        instance.group(
            Codec.STRING.fieldOf("harvestedBy").forGetter(FoodMetaComponent::harvestedBy),
            Codec.LONG.fieldOf("harvestTime").forGetter(FoodMetaComponent::harvestTime),
            Codec.STRING.fieldOf("origin").forGetter(FoodMetaComponent::origin),
            Codec.INT.fieldOf("freshnessTicks").forGetter(FoodMetaComponent::freshnessTicks),
            Codec.STRING.fieldOf("specialModifier").forGetter(FoodMetaComponent::specialModifier)
        ).apply(instance, FoodMetaComponent::new)
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, FoodMetaComponent> STREAM_CODEC =
        StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, FoodMetaComponent::harvestedBy,
            ByteBufCodecs.VAR_LONG,    FoodMetaComponent::harvestTime,
            ByteBufCodecs.STRING_UTF8, FoodMetaComponent::origin,
            ByteBufCodecs.VAR_INT,     FoodMetaComponent::freshnessTicks,
            ByteBufCodecs.STRING_UTF8, FoodMetaComponent::specialModifier,
            FoodMetaComponent::new
        );
}
```

### Step 2 — Register the DataComponentType

```java
// ModComponents.java
public class ModComponents {

    public static final DeferredRegister<DataComponentType<?>> DATA_COMPONENT_TYPES =
        DeferredRegister.createDataComponents(BakersBounty.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<FoodMetaComponent>> FOOD_META =
        DATA_COMPONENT_TYPES.register("food_meta",
            () -> DataComponentType.<FoodMetaComponent>builder()
                .persistent(FoodMetaComponent.CODEC)
                .networkSynchronized(FoodMetaComponent.STREAM_CODEC)
                .build()
        );
}
```

Register to the event bus in your main mod class:

```java
// BakersBounty.java constructor
ModComponents.DATA_COMPONENT_TYPES.register(modEventBus);
```

### Step 3 — Write the component onto an ItemStack

Do this wherever the item is created (e.g., block entity output, loot table override, crafting result hook):

```java
ItemStack bread = new ItemStack(ModItems.COARSE_FLATBREAD.get());

bread.set(ModComponents.FOOD_META.get(), new FoodMetaComponent(
    player.getName().getString(),   // harvestedBy
    level.getGameTime(),            // harvestTime
    getOriginString(player),        // origin — see helper below
    6000,                           // freshnessTicks (5 min at 20 tps)
    ""                              // specialModifier — empty = none
));
```

Helper for origin string:
```java
private static String getOriginString(Player player) {
    BlockPos pos = player.blockPosition();
    String biome = player.level().getBiome(pos).unwrapKey()
        .map(k -> k.location().getPath())
        .orElse("unknown");
    return biome + ", " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
}
```

### Step 4 — Read it in `appendHoverText`

```java
private static final int MAX_FRESHNESS_TICKS = 6000; // define once per item class

@Override
public void appendHoverText(
    ItemStack stack,
    Item.TooltipContext context,
    List<Component> tooltipComponents,
    TooltipFlag flag
) {
    FoodMetaComponent meta = stack.get(ModComponents.FOOD_META.get());

    if (meta != null) {
        // --- Freshness bar ---
        int freshPercent = (meta.freshnessTicks() * 100) / MAX_FRESHNESS_TICKS;
        ChatFormatting freshnessColor = freshPercent > 66 ? ChatFormatting.GREEN
                                      : freshPercent > 33 ? ChatFormatting.YELLOW
                                      :                     ChatFormatting.RED;
        String freshnessLabel = freshPercent > 66 ? "Fresh"
                              : freshPercent > 33 ? "Aging"
                              :                     "Stale";

        tooltipComponents.add(Component.empty()); // spacer
        tooltipComponents.add(
            Component.literal("Freshness: " + freshnessLabel + " (" + freshPercent + "%)")
                .withStyle(freshnessColor)
        );

        // --- Origin ---
        tooltipComponents.add(
            Component.literal("Origin: " + meta.origin())
                .withStyle(ChatFormatting.GRAY)
        );

        // --- Harvested by ---
        tooltipComponents.add(
            Component.literal("Harvested by: " + meta.harvestedBy())
                .withStyle(ChatFormatting.GRAY)
        );

        // --- Special modifier (only if present) ---
        if (!meta.specialModifier().isEmpty()) {
            tooltipComponents.add(
                Component.literal("✦ " + meta.specialModifier())
                    .withStyle(ChatFormatting.AQUA)
            );
        }

        // --- Separator before advanced section ---
        tooltipComponents.add(
            Component.literal("─────────────────────")
                .withStyle(ChatFormatting.DARK_GRAY)
        );

        // --- Advanced: only visible with F3+H ---
        if (flag.isAdvanced()) {
            tooltipComponents.add(
                Component.literal("Harvest tick: " + meta.harvestTime())
                    .withStyle(ChatFormatting.DARK_GRAY)
            );
        }
    }

    super.appendHoverText(stack, context, tooltipComponents, flag);
}
```

---

## Approach 3: `ItemTooltipEvent` (client-side event)

Use this to add tooltip lines to **vanilla items or other mods' items** — without subclassing them.
Must be registered on the **GAME bus** and restricted to **client dist**.

```java
// ClientTooltipEvents.java
@Mod.EventBusSubscriber(
    modid = BakersBounty.MOD_ID,
    bus   = Mod.EventBusSubscriber.Bus.GAME,
    value = Dist.CLIENT
)
public class ClientTooltipEvents {

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();

        // Example: warn that vanilla wheat is replaced
        if (stack.is(Items.WHEAT)) {
            event.getToolTip().add(
                Component.literal("⚠ Replaced by Baker's Bounty seeds")
                    .withStyle(ChatFormatting.DARK_RED)
            );
        }

        // Example: add info to any item in a custom tag
        if (stack.is(ModTags.Items.BAKERSBOUNTY_FOOD)) {
            event.getToolTip().add(
                Component.literal("Baker's Bounty food item")
                    .withStyle(ChatFormatting.DARK_GREEN)
            );
        }
    }
}
```

---

## Styling Reference

```java
// Named color (16 Minecraft colors)
.withStyle(ChatFormatting.GOLD)

// Arbitrary hex color
.withStyle(style -> style.withColor(TextColor.fromRgb(0xE8C87A)))

// Bold
.withStyle(style -> style.withBold(true).withColor(ChatFormatting.WHITE))

// Italic gray — the standard Minecraft "lore" look
.withStyle(style -> style.withItalic(true).withColor(ChatFormatting.GRAY))

// Strikethrough — good for "stale" or "ruined" food
.withStyle(style -> style.withStrikethrough(true).withColor(ChatFormatting.RED))

// Empty spacer line
tooltipComponents.add(Component.empty());

// Visual separator
tooltipComponents.add(
    Component.literal("─────────────────────")
        .withStyle(ChatFormatting.DARK_GRAY)
);
```

### `ChatFormatting` color values

| Constant | Color |
|---|---|
| `BLACK` | #000000 |
| `DARK_BLUE` | #0000AA |
| `DARK_GREEN` | #00AA00 |
| `DARK_AQUA` | #00AAAA |
| `DARK_RED` | #AA0000 |
| `DARK_PURPLE` | #AA00AA |
| `GOLD` | #FFAA00 |
| `GRAY` | #AAAAAA |
| `DARK_GRAY` | #555555 |
| `BLUE` | #5555FF |
| `GREEN` | #55FF55 |
| `AQUA` | #55FFFF |
| `RED` | #FF5555 |
| `LIGHT_PURPLE` | #FF55FF |
| `YELLOW` | #FFFF55 |
| `WHITE` | #FFFFFF |

---

## Tooltip Layout Example

The following shows one possible layout for a food item with full metadata. Actual layout should be designed per item type.

```
[Item Name]                          ← white, automatic
                                     ← Component.empty()
Freshness: Fresh (82%)               ← GREEN / YELLOW / RED
Origin: plains, 200, 64, 300         ← GRAY
Harvested by: Benji                  ← GRAY
✦ Sun-dried                          ← AQUA (only if modifier present)
─────────────────────────────        ← DARK_GRAY separator
Flour: Coarse  •  Leavened: No       ← DARK_GRAY
                                     ← (F3+H) Harvest tick: 142033
```

---

## Required Imports

```java
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
```

---

## Notes

- `appendHoverText` is called on **both** client and server during search tree init (with a `null` player). Guard any player-dependent logic with a `null` check on `context.level()` or the player.
- `DataComponent` data persists through world save/load and syncs to clients automatically when `networkSynchronized` is set.
- `TooltipFlag.isAdvanced()` is `true` only when the player holds **F3+H**. Use it to hide internal/debug data from normal players.
- Always call `super.appendHoverText(...)` at the end to preserve any component tooltips registered elsewhere (e.g., enchantments, durability).
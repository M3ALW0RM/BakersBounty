# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

**Baker's Bounty** (in full: Kith & Kitchen: Baker's Bounty) is a NeoForge mod for Minecraft 1.21.1 that adds a tiered grain-processing and baking system. It is additive-only — vanilla is never worse off, with one exception that Benji chose: Minecraft's own bread recipe is gone, because it defeats the purpose of the mod. Bread from chests and villagers stays.

- **Mod ID:** `bakersbounty`
- **Package:** `com.mcmodders.bakersbounty`
- **Platform:** NeoForge 21.1.230, Java 21

Kith & Kitchen is the set of mods this belongs to. Benji titles its mods "Kith & Kitchen: <name>", so use that where players see a mod's title: mod list, creative tab, update page. Never change a mod id to match, because that deletes the mod's items from existing worlds.

## Build Commands

```powershell
# Generate data files (recipes, loot tables) into src/generated/resources/
./gradlew runData

# Build the mod jar
./gradlew build

# Launch the game client for in-game testing
./gradlew runClient

# Launch a headless dedicated server
./gradlew runServer

# Refresh dependencies if the IDE has missing libraries
./gradlew --refresh-dependencies
```

The standard dev cycle is `runData` → `build` → `runClient`. The `src/generated/resources/` folder is auto-included in the build and should be committed to git.

## Architecture

### Foodways

`foodways/` is a second mod (`foodways`, package `com.mcmodders.foodways`): the shared base of the Kith & Kitchen food mods. It is a Gradle subproject with its own jar (`foodways/build/libs`), so it must never use anything from `bakersbounty`. It is a separate download that the other mods require in their `neoforge.mods.toml`, never packed into their jars (Benji's call). Once there is a release, raise `mod_version` in `foodways/gradle.properties` whenever a mod needs something new from it: the mods require at least the version they were built with, and that is all that stops players from using one that is too old.

- It owns flavors, the counting of them (`Dish`), how they are described (`DishText`) and the ingredient data for vanilla items (`FoodwaysData`).
- Food mods describe ingredients in the data map `foodways:ingredient` (ours: `ModDataMapProvider`) and put the `foodways:dish` component on food.
- Ingredients are weighed. `Part` says how many grams one ball of dough (a portion) takes, the data map says what an item weighs, and the component `foodways:weight` overrides that. Every weight is a multiple of `Weight.STEP`, 5 g. `Weight.take` uses chopped pieces first and gives back what is left of the last whole item as `ChoppedItem`: one item for every ingredient, in pieces of 5 g that stack by variety. New recipes that use ingredients should go through it. An item that is only part of another, such as half a plum, has the component `foodways:chopped_from` and counts as the whole one in a dish.
- `InDish` (component `foodways:in_dish`) is how one ingredient differs from its kind in a dish: strength, an extra flavor and color. `Dish.Ingredient` keeps it, so bread remembers it. It also keeps the name of the variety, which shows only in the list of ingredients when holding Shift, never in the food's name (Benji's call). `called` is for an ingredient that is a different food by its traits, such as chickpeas and lentils, and does show in names.
- Flavors are taste only. No flavor, ingredient or single food gives an effect, because that turns cooking into potion making (Benji's call). Effects come from the whole meal, and `MealKind` is the only place that ties one to food.
- `./gradlew runData` generates data for all the mods. Launch the game from the root project.

### Breeding and Plant Plenitude

`plants/` is a third mod, Kith & Kitchen: Plant Plenitude (id `kithplants`), for plants that any food mod can use. It is optional: it runs with `runClient`, but Baker's Bounty must work without it and never use its code, and its jar is separate (`plants/build/libs`). It builds on Foodways.

- `foodways/breeding/` is shared by anything that can be bred. `Climate` is a biome's temperature and downfall in coarse steps, `Strain` is what a plant passes on (component `foodways:strain`, on harvest and seeds), and `Strain.vary` is the only place where a generation changes. No trait may be simply better: suiting one climate means suiting another less.
- The chili (`chili/`) is Benji's design: a base, 1 to 3 sections with 0, 1 or 2 fruit stems, and a top, at most two blocks tall. `ChiliShape` decides sections, chilies and harvests from how many steps the climate is off. The model and the harvest both use it, so what you see is what you pick.
- `ChiliBlockEntity` is in the lower block only and never ticks. It hands the model what it needs (`ChiliModel`, part of the chunk, not a renderer). The parts are plain models in `models/block/chili/`.
- What the chili is like is bred too, in `Looks`: size, form, color and taste, each with 0 for the wild one. `ChiliLooks` says what the numbers mean. A color is a gradient from green, and how far along it a chili gets shows how well it suits the place. No gradient may pass through the end color of another. Size sets the weight and shifts the spice: small is one step hotter than the strain, large one milder (Benji's idea). Bigger ones take longer to fill out.
- Crouching and using a plant picks its chilies green at the stage before ripe (`ChiliBlock.GREEN`, Benji's call). They have the component `kithplants:green`, are a step milder and bitter, and give no seeds. `ChiliBlock.onUse` makes that work with something in hand.
- A plant drops the seed that was planted until it has been ripe once, and its own after that (`ChiliBlockEntity.getSeedStrain`, Benji's call). Otherwise players dig plants up early to read the seed and try again. Never show or drop the strain of a plant that hasn't fruited.
- Pointing up means growing, hanging down means ripe. Leaves and stems use the grass color. Picked chilies and seeds hold only what follows from their strain, so that they stack (Benji's call): never save anything about the place or the harvest on them. `ChiliItem.of` makes them, and its `verifyComponentsAfterLoad` brings older ones up to date.
- Garlic (`garlic/`) breeds the other way round: a clove is a copy of its parent, and only plants grown from seed go through `Strain.vary`. A ripe plant left standing flowers and sets seed. There is no crossing (Benji's call).
- One to three garlic plants share a block, each with its own strain and age (Benji's idea). `GarlicPlant` is one of them, and `GarlicBlockEntity` holds them by spot, because the block state has nothing. Whatever a player does to the block goes to the plant they aim at (`GarlicBlockEntity.getAimed`).
- The scape (Benji's idea) comes up before the bulb is ripe. Crouching and using cuts it: early for a fuller bulb, later only for the scape, and never a flower after that. `garlic_scape` has no strain, so it tells nothing about a plant from seed.
- Garlic that is never pulled up withers and sprouts again (`GarlicPlant.old`), with one scape each time round and a small bulb (Benji's call). Bone meal never makes a plant die back.
- `Looks.pattern` is on top of the color: streaked skin on garlic, the leaf color on trees.
- Crowding is only `GarlicPlant.crowd` and `GarlicLooks.BY_CROWD`. `GarlicLooks.cloves` turns strain, climate and crowd into the cloves in a bulb, which the model, the text and the harvest all use. A bulb keeps only its strain and that number (`kithplants:cloves`).
- The clove is the ingredient, not the bulb, so every clove is either cooked or planted. `TakeApartRecipe` splits bulbs and opens chilies.
- Only whole bulbs roast (Benji's call), on a campfire or in the stone oven. Everything in Plant Plenitude must be possible without Baker's Bounty, so `RoastingRecipe` does it on the campfire, and the oven takes them as a `Roastable`. `garlic_roasted_clove` is an ingredient of its own: sweet, and one step less strong, but never below one (`GarlicLooks.strength`). Benji may want to squeeze it into sauces or pastes later.
- Thyme (`thyme/`) is a bush in one block that is shaped and kept, never replanted. `ThymeSide` is one of its four sides, trimmed by itself: lightly for a bushier one, or crouching to cut them all back. A side left alone for long turns to bare wood until it is cut back, but nothing ever kills a bush.
- Thyme has no seeds. Now and then a side grows one odd branch (`Strain.sport`), and planting that sprig is the only way to a new kind. Bone meal never brings one. Kinds are a scent (`Looks.form`) and a leaf color (`Looks.color`), and the flowers go with the leaves (Benji's call).
- Thyme grows the same in every climate, so its strain always holds the same one, and the item tag `foodways:hides_climate` keeps that out of the tooltip.
- The same `ThymeBlock` grows in a flower pot (`ThymeBlock.Potted`), smaller. Sprigs used on the underside of a block hang as `ThymeBunchBlock` and are dry after a day (`SlowClock` in Foodways).
- A thyme bush is drawn as single stems with gaps between them, because a leafy cushion looked too dense (Benji). `ThymeModel.FAN` places them, and the parts are one upright stem each.
- Chestnut and plum (`tree/`) are trees of one root and what follows from it. `TreeBlockEntity` is only in the root, never ticks and knows everything: the trunk's strain and a `Branch` for each slot. `TreeShape` says where trunk, limbs and leaves go, and `build` puts them there, so a tree is changed by changing the root and building again. Leaves and limbs find their tree with `TreePart.find`. Leaves that a player broke are in `TreeBlockEntity.bare`, and come back a few at a time.
- Trunk strength (`Strain.strength`) makes a tree taller with more branches, and each branch it grows bear less, which is why people graft (Benji's rule). Strength and climate count only for the trunk: a graft bears as much as it did at home, by the climate that its new trunk is in. Never let a graft's own climate or strength matter otherwise.
- Our trees graft onto each other, whatever kind, and never onto Minecraft's (Benji's call). A graft copies its tree, while nuts and pits vary, by three generations at once because a tree takes so long.
- Wild plums vary a little in color and taste (`TreeLooks.wild`, Benji said yes). Large, golden and sweet fruit, colored leaves and mighty trunks have to be bred. Wild chestnuts are all alike.
- All branches of one variety on a tree flower and bear together, while grafts of other varieties keep their own time (Benji's rule, `TreeBlockEntity.turnSeason`). The next flowering waits until all fruit of that variety is gone.
- A tree shows what it is worth only once it has borne. Shears cut any grown branch from the start (Benji: only wild trees was "silly"), but a cutting from a tree that hasn't borne doesn't say what it bears (`kithplants:unproven`) until the graft has. A tree that hasn't borne gives back the planted seed, as with chilies.
- Beans (`bean/`) stand for all legumes (Benji's rule), and the traits decide which: `BeanLooks.name` goes by shape, and by height for peas and chickpeas. Height is `Looks.taste`, roots are `Strain.strength`.
- A climbing bean shares its block with a wooden fence post: `BeanVineBlock` is a fence and keeps which one it was. A bean bred to one block tall is a bush and needs none (`BeanPlantBlock`, which is also the wild one on a dead sapling). The foot holds the whole plant, the blocks above only their post.
- `Feeding` is what only beans do (Benji's rule): plants around the foot of a green one that aren't fully adapted act one climate step better, never more than one, and adapted ones ripen sooner. Seeds still vary toward the real climate. A plant that can be fed implements `Feedable`, which decides for itself what being fed does. Beans never feed beans, and nothing is ever slowed down.
- Roots set reach against pods: deep feeds eight blocks and bears least, shallow feeds none and bears most.
- Green pods can be picked again and again, until the first pod on the plant has dried. Dry beans are both food and seed. A plant dug up before gives back the planted bean.
- Beans are bred after Mendel, unlike every other plant here (Benji's design). `Bean` is all that is in one: `Genes` (two copies of each trait), climate and name. Its `strain()` is only what shows, so the rest of the code can stay as for any plant. Nothing changes when a bean is planted.
- A flower is pollinated once (`BeanBlockEntity.pollinate`), each block of a vine by itself, and every bean from it is the same (Benji's rule), so they stack. A feather takes pollen and brings it to another plant, which fruits at once. Otherwise the flower takes pollen from a random plant that flowers within 8 blocks, or its own.
- Color is five genes: two pick one of four gradients, and three say how dark the bean is along it. RGB genes were too wild (Benji's call), so every gradient stays in colors that real beans have (`BeanLooks.GRADIENTS`). The wild gradient hides the others, while shades add up, so a child is in between. Names for colors are only the nearest word (`BeanLooks.Word`).
- Spots are inherited one by one and drawn by the game (`SpottedBeanModel`, Benji's idea, after Spinda). `BeanLooks.isSpotted` decides where, and the `_places` texture of each icon says where on its bean a pixel lies. A new bean icon needs one too. The icons are gray and tinted by the game, one set for each of `BeanLooks.KINDS`.
- `BeanBagItem` holds many kinds as `BagContents`. A draw by chance depends only on the contents, so client and server draw the same. In the pot, a bag is one ingredient: it implements `IngredientSack` from Foodways.
- `Spots` is for blocks where only the part a player aims at counts: `SpotOutline` outlines it.
- `PlantModel` is the base for plants drawn from parts.

### Entry Points

- **`BakersBounty.java`** — Main `@Mod` class. Wires all registries to the mod event bus.
- **`client/ClientEvents.java`** — Client-only setup: render layers, block entity renderers, extra models.

### Registry Pattern

All content is registered via `DeferredRegister` instances defined as `public static final` fields in the `registry/` package:

| Class | What it registers |
|---|---|
| `ModBlocks` | Blocks |
| `ModItems` | Items + the `CREATIVE_MODE_TABS` deferred register |
| `ModBlockEntities` | Block entity types |
| `ModRecipes` | Recipe serializers and recipe types |
| `ModMenus` | Menu types |
| `ModLootModifiers` | Global loot modifier serializer codecs |

Each registry class has a `register(IEventBus)` method called from `BakersBounty`'s constructor.

### Block + Block Entity Pattern

Blocks that need state go in `blocks/`, block entities in `blockentities/`. The Quern is the reference implementation:

- `QuernBlock` extends `BaseEntityBlock`, implements `MapCodec`, holds a `FACING` `DirectionProperty`, and handles `useWithoutItem` interaction to drive the block entity.
- `QuernBlockEntity` stores `inputItem` (up to 12 of one kind of seed) and `grindingProgress`; three turns grind the whole load. It uses `HolderLookup.Provider` in `saveAdditional`/`loadAdditional` and sends client updates via `ClientboundBlockEntityDataPacket`.
- `QuernBlockEntityRenderer` renders the top stone, which turns, and the seeds in its hole. Registered in `ClientEvents.registerRenderers`.

### Custom Recipe Type Pattern

`QuernRecipe` is the reference for adding new machine recipe types:

1. **Recipe class** (`recipes/QuernRecipe.java`) — implements `Recipe<SingleRecipeInput>`, has an inner `Type` singleton and an inner `Serializer` with `MapCodec` and `StreamCodec`.
2. **Registry entries** (`registry/ModRecipes.java`) — registers the serializer and type via `DeferredRegister`.
3. **Recipe builder** (`datagen/QuernRecipeBuilder.java`) — implements `RecipeBuilder` for use inside `ModRecipeProvider`.

For a crafting recipe with a chance of something extra, use `BonusShapelessRecipe.addTo(output, bonus, chance)` in the builder's `save`.

### Data Generation

`DataGenerators.java` is annotated with `@EventBusSubscriber` and registers providers on `GatherDataEvent`. Providers output to `src/generated/resources/`.

- **Recipes:** `ModRecipeProvider` (extends `RecipeProvider`). Use `QuernRecipeBuilder.grinding(...)` for quern recipes; use standard NeoForge builders for crafting/shapeless.
- **Loot tables:** `ModBlockLootTableProvider`.
- Loot modifier JSONs (`src/main/resources/data/bakersbounty/loot_modifiers/`) are hand-written, not generated.

### Loot Modifiers

`SwapLootModifier` replaces one item with another in any loot table. It is codec-based (`MapCodec`) and registered in `ModLootModifiers`. Active modifiers are listed in `data/neoforge/loot_modifiers/global_loot_modifiers.json`.

### Dough Shaping

`DoughShaping.plan(...)` holds all the shaping rules, for dough in the hand and on a block. `ShapingWheelScreen` uses it for the preview (through a `ShapingTarget`), and the server uses it again when the payload arrives, so never trust or repeat the rules on the client. To add a shape, add it to `DoughShape`, `DoughItem.get`, `DoughShaping.plan`, the choices in `ShapingTarget` and `DoughBlockEntityRenderer`. `DoughShape.getHalves` says how much dough one takes, in half balls, because a bun is half a ball.

### Scoring

`Scoring` is the pattern cut into dough or bread, as the component `bakersbounty:scoring`. It is only for looks and must never change food values (Benji's rule). Using a sickle on loaf dough on a block opens `ScoringMenu`, whose one slot cuts the moment a pattern goes in and gives the pattern back. `DoughShape.isLoaf` says what can be scored: round loaves, long loaves and buns, which also all need starter and a stone oven.

To add a pattern, add it to `Scoring`, two textures in `textures/block/scoring/` (seen from above, for round and `_long` loaves), a recipe, its text, a pattern icon, a `score_<bread>_<pattern>.png` for each bread, and a layer with that texture in the loaf, long loaf and bun models. `ClientEvents` colors those layers. These models have `many_layers` as their parent, because Minecraft's own `item/generated` stops at five layers.

On the 3D bread, `Breads.cuts` lays the texture flat over the steps of the loaf. It has no thickness and no animation (Benji's call), and only its color changes while baking, separately from the crust.

### Dough Made on a Block

`DoughBlock` has no item: `FlourItem` places it, and it drops its own contents. `DoughBlockEntity` holds the steps (flour, water, kneads, shape) and counts in balls. It sends clients the last action and its age, which `DoughBlockEntityRenderer` animates.

Dough carries its traits in data components: `grains` if it isn't all wheat, `rustic` if it was shaped before it was smooth, `risen` if there is starter in it, `scoring` if it was scored, and `foodways:dish` if anything was added to the flour. Whatever turns dough into another item must copy them with `DoughTraits.of(from).applyTo(to)`, and dough recipes must use `DoughBakingRecipe` or `OvenBakingRecipe`, or the bread loses them.

`DoughOverlay` previews what an ingredient adds. It asks the same `getProblemAdding` as the server does, so keep the rules there.

### Grains and Flour

`Grain` is where a grain's differences live: presses until smooth, rising time, how high a loaf climbs (which is also its slices), what its flatbread adds, color. Each grain has one flour and one sac item, and `Grind` (gritty or coarse) is the component `bakersbounty:grind` on them. Chestnut is a `Grain` too, only coarse (`getGrinds`), and its flour brings its own sweet flavor. It is ground from the item tag `c:nuts/chestnut`, because Baker's Bounty has no chestnuts and must not know Plant Plenitude; the recipe is off while that tag is empty. A nut gives a flour for each 10 g. It has no gluten, and dough needs at least half flour that has (`Blend.holdsTogether`, Benji's rule): the pile takes no more chestnut than that, and no water before. The text only says "Too much Chestnut", never the ratio (Benji's call). To add a grain, add it to `Grain` with its two items, recipes (`ModRecipeProvider.grinding`), text and icons.

`Blend` is the mix of grains in dough or bread, and everything a grain decides is averaged over it. It is the component `bakersbounty:grains`; without it, something is all wheat. There is no blended flour item: blending happens in the pile (`DoughBlockEntity.getHeaped`), one grain per click (Benji's call). Dough and bread items still differ by grind only.

### Starter and Rising

`Starter` is the state of a bowl of starter, on the item and in `StarterBlockEntity` (which is also a bowl of water set down on a block). It only changes on a block. `Rise` is how far dough has risen: dense, risen or tangy. Shaped dough with starter rises in `DoughBlockEntity.tick`, three times as fast within two blocks of a warm oven. Both use `SlowClock`, so nights slept through and time spent unloaded count.

A loaf needs starter (`DoughShaping.needsStarter`), so loaf dough has the `risen` component by default. The plain loaf item is risen bread. Rising changes slices and variety, never food values. Tangy bread has the starter in its dish, which is where its sour taste comes from. `TabletopBlock` is the base for things set down on a block.

### Stone Oven

`StoneOvenBlockEntity` holds the fuel, the heat and up to four things on the floor (`Loaf`). Its `tick` runs the same on both sides, so browning is smooth without updates; the server syncs whenever something happens. `StoneOvenBlock` turns world positions into oven positions (mouth at -z, fire at +z) and has a hollow shape, so the player can aim at what is inside. What bakes is the recipe type `bakersbounty:oven_baking` (`OvenBakingRecipe`), whose time is until golden by a hot fire.

Anything else goes in by implementing `Roastable` from Foodways, so that the oven knows no other mod. It is raw until bread would be golden and then stays the same. `RoastRenderer.register` lets its mod draw it in there. `getPileSize` lets small things such as chestnuts roast by the handful on one spot (up to 8, Benji said yes). Check `Loaf.isRoast` before `getDoughItem`.

`Bake` is how far bread is baked: soft, golden or crusty. Golden is plain bread. The others are in `foodways:variety`, together with how far the bread has risen, which is what makes a meal count them as different foods. Baking color changes no food values. Bread in the oven never burns or gets lost.

`Breads` and `Boxes` draw dough and bread for every renderer. A food with `foodways:slices` is cut at the table, and `SettingRenderer.register` lets a mod draw its food in 3D there.

### Candle Meals

The `meal/` package of Foodways. A meal has a host, which is Minecraft's own candle or campfire. `Meals` handles the clicks, starts a meal when a candle is lit with food in reach or a campfire is used with an empty hand, and ends it. The candle goes out at the end; the campfire burns on, because it also bakes, and never starts a meal by being lit. `SettingBlock` is the food on one block, in four spots; it has no item and drops what nobody has bitten. `MealReading` holds the rules for kind and length, for the preview and the meal both. Food on the table follows Minecraft's own hunger check (`SettingBlockEntity.canFeed`). A full player can snack: one bite of each different food, for half the effect time (`MealReading.snack`), and the meal counts foods tasted, not finished. Running meals are not saved: after a restart the food is still there and the meal is started again by hand. Hot foods are the item tag `foodways:hot_foods`, and breads are `c:foods/bread`.

### Stew

The `stew/` package of Foodways, the only dish Foodways has itself (Benji's call: it belongs there and not in Baker's Bounty). It must work without the other mods.

- `Stewing` turns a campfire and a cauldron used on it into `StewPotBlock`, one block, because a cauldron standing above a campfire is too high to look into. It extends `CampfireBlock` and is in `minecraft:campfires`, so lighting, dousing and meals work as at any campfire. An empty hand stirs as long as the stew needs it, and only then starts a meal.
- `StewPotBlockEntity` holds water, up to 6 additions (each one portion for every bowl, the same one again is allowed), stirs and simmering. Stirring comes first, then it simmers while the fire burns (`SIMMER_TICKS`), and only then it can be served. Nothing more goes in once it is ready (Benji's call). Its `tick` runs the same on both sides, as in the stone oven. `getProblemAdding` has the rules, for `StewClient`'s preview and the server both.
- `StewItem.isSoup` tells soup from stew (Benji's rule): a stew has at least 4 additions and one of them is in the item tag `foodways:thickeners`, which any mod or datapack can add to. We add our flours. Things in `foodways:dissolves` leave no pieces. They are the same item, and `foodways:variety` makes a meal count them as different foods.
- Dough balls cook as dumplings (Benji's idea): 2 for a full pot, as one addition. The pot shows one for each addition and every bowl gets one. An item does that by implementing `Dumpling`, which is counted, not weighed. `Dish.Ingredient.mixedIn` keeps what is in the dough. That includes the flour, so its flavor counts, and `Dumpling.getName` puts the grains on the ingredient line ("Wheat and Chestnut Dumpling") but never in the name of the stew. `Ingredient.additions` is what is mixed in besides the flour.
- `StewItem.of` makes a bowl from a `Dish`: food values, name and look all follow from it. Anything a campfire can cook counts as cooked. A stew gives no effect.

### Client / Server Split

- Server-only logic stays in `blocks/`, `blockentities/`, `recipes/`, `loot/`.
- Client-only code lives under `client/` and is guarded by `@EventBusSubscriber(value = Dist.CLIENT)`.

## In-Game Text

Text in the game states information and never talks to the player: "Too dry to knead | Water 1/2", not "You need to add more water".

Leave consequences for the player to discover (Benji's call). Say what state something is in and which keys act on it, not what comes of it: "Dying back", not "Sprouts again, smaller bulb" or how many cloves are in a bulb still in the ground. A harvested bulb does say how many.

Never show hunger, saturation or eating time. AppleSkin and other mods do that (Benji's call), and read them from the `FOOD` component, so that must always hold the real values. "Rustic: more filling" shows only while kneading and on the shaping wheel, where the player chooses it.

An item's tooltip says what the thing is, in as few lines as possible: never how to use it, what it turns into, what it is good for, or anything its name says already. Players explore and try things, or read the help book (Benji's call; the book is planned, not built yet). At the crosshair, show the state, what a click would put in, the keys, and why something is refused. No tips such as "Faster near a warm oven".

A finished bread says in its name what it is (puffy, dense, tangy, soft, crusty) but never explains why, or what that does in a meal.

## Update Page

`docs/` is the public page for players, built by GitHub Pages and made like a cooking magazine (Benji's idea): the home page is the cover, `/mods/` a plate with the mods, and each mod has a page set like The Joy of Cooking. Every picture is listed in `docs/_data/art.yml`, so that an artist's can replace it, and no template may name one itself. What the mods need and give each other is only on `/connections/`, from `docs/_data/connections.yml`, never on a mod's page (Benji's call). When a pull request makes a line on a mod's page wrong, or adds a big feature, change `docs/_mods/<mod>.md` in the same pull request. Don't write posts, except for the milestones listed in `docs/README.md` (Benji's call).

## AI-Generated Art

Record every art asset (texture, model, icon, sound) that AI makes or changes in `AI_ASSETS.md`, in the same commit as the asset.

## Critical NeoForge Gotchas

- Loot table output folder is `loot_table` (singular), not `loot_tables`.
- Recipe JSON result field is `"id"`, not `"item"`.
- NBT serialization requires `HolderLookup.Provider` — never use the old `CompoundTag` APIs that don't take a registries parameter.
- Block `MapCodec` must be implemented and returned from `codec()`.
- Always prefer data generation over hand-written JSON.

## Current Feature State

| Feature | Status |
|---|---|
| Einkorn crop (`EinkornBlock`): 10% chance of a wheat seed from each ripe plant, by hand or when its dried sheaf is made into seeds | Implemented |
| Ground Stone item (crafting remainder) | Implemented |
| Quern: up to 12 seeds of one grain, ground together in 3 turns | Implemented |
| Einkorn and wheat flour, each gritty or coarse, + flour sacs (storage only, 9 flour each way) | Implemented |
| Einkorn and wheat dough differ: kneading, rising, loaf height and slices, filling flatbread. Grains blend in the pile | First version, to be judged by playing |
| Dough by hand on any solid block (`DoughBlock`): heap flour (3 per click, up to 4 balls), pour water, knead with an empty hand (3 to 6 presses, by grain; stopping early makes rustic bread: more filling, slower to eat), hold use to shape or take it as balls, pick up. The only way to make dough: it has no crafting recipe | Implemented |
| Ingredients in dough: up to 2, dropped into the well before kneading, vanilla items only. Starter doesn't count as one. No meat or fish. New plants wait for Benji | Implemented |
| Foodways: ingredient data and flavors as taste | Implemented |
| Weights: ingredients in grams, dough takes a weight, the rest is given back chopped | First version, to be judged by playing |
| Soup and stew in Foodways: cauldron on a campfire, water, up to 6 ingredients by weight, stirred by hand, simmered, served in bowls. A stew needs a thickener. Dough balls become dumplings | First version, to be judged by playing |
| Meals: set food around an unlit candle and light it, or around a campfire and use it with an empty hand, eat in bites (when full, one bite of each food for half the effect time), effect at the end (Hot Supper or Cold Meal) | First version, to be judged by playing |
| Chili in Plant Plenitude: wild in savannas, bred toward your climate by planting the seeds of the best plants, picked 2 to 6 times. Size, form, color and spice are bred as well. Can be picked green | First version, to be judged by playing |
| Garlic in Plant Plenitude: wild in forests and meadows, 1 to 3 to a block, pulled up in three tugs, cloves copy and seeds vary, crowding makes smaller bulbs. Scapes to cut, streaked skins, and plants left in the ground come back. Whole bulbs roast on a campfire or in the stone oven | First version, to be judged by playing |
| Thyme in Plant Plenitude: a bush trimmed side by side, turns woody when neglected, new kinds from odd branches, pots, drying. 4 scents and 3 leaves | First version, to be judged by playing |
| Chestnut and plum trees in Plant Plenitude: wild in forests and plains, trunk strength against fruit, branches cut with shears and grafted between our own trees, fruit picked or shaken down. Chestnuts roast on a campfire or by the handful in the stone oven, and grind into sweet flour in the quern. Plums can be halved | First version, to be judged by playing |
| Beans in Plant Plenitude: wild in jungles, climb up to 3 wooden fence posts or grow as bushes, bred into peas, chickpeas, lentils and broad beans. Two copies of every gene, colors along four gradients, inherited spots, pollinated with a feather. Picked green or dried, dry ones thicken stew. Green plants feed the ones around them. A bean bag holds 256 of many kinds | First version, to be judged by playing |
| Feasts, packed lunches, regions, freshness | Not yet started |
| Shaping wheel (`dough/`): hold use on dough to shape it into flatbread (small or big) or a twist (needs a stick each, returned after eating). Only shaped dough bakes, on a campfire | Implemented |
| Round loaf (2 balls with starter in them, on the shaping wheel). Bakes only in a stone oven | First version, to be judged by playing |
| Long loaf (2 balls, more and smaller slices) and buns (4 from 2 balls, eaten one by one, 4 share a spot in the oven), both with starter and in a stone oven | First version, to be judged by playing |
| Scoring: sickle on loaf dough, one slot, one of six patterns that are kept | First version, to be judged by playing |
| Starter: flour in a bowl of water on a block, bubbles after a day, grows on flour, goes quiet but never dies | First version, to be judged by playing |
| Rising: shaped dough with starter rises on a block. Loaves are dense (4 slices), risen (8) or tangy (6), flatbread and twists puffy or tangy | First version, to be judged by playing |
| Stone oven: one block, no menu. Logs, charcoal or coal; bread placed and taken by hand where the player aims, faster by the fire; soft, golden, crusty | First version, to be judged by playing |
| Bowl of Water (use a vanilla bowl on a water source; for dough and starter, 4 uses, refillable) | Implemented |
| QuernRecipe custom recipe type | Implemented |
| SwapLootModifier (grass → einkorn seeds) | Implemented |
| Creative tab with all items | Implemented |
| Minecraft's bread recipe switched off (`ModRecipeProvider`) | Implemented |
| Wheat threshing recipe | Implemented (shapeless) |
| Sickle, sheaves, stooks and sun drying | Implemented |
| Swappable millstones | Not yet started (quern always has one) |
| Kneading Table, more bread shapes, freshness | Not yet started |
| Mill, cooling racks, named starters | Not yet started |
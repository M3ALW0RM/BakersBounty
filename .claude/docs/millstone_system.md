# Millstone & Grinding System — Baker's Bounty Reference Doc
*For Claude Code sessions. Companion to PROJECT_SUMMARY.md and tooltip_system.md.*

---

## Overview

Grain grinding is a multi-step process using a progression of tools. The fineness of flour achievable depends on the tool used and the millstone installed. Players refine flour by repeatedly passing it through a grinder — each pass moves it one step finer, up to the ceiling of the installed millstone.

---

## The Flour Ladder

Six tiers of grain coarseness, from raw to refined:

```
Whole → Cracked → Gritty → Coarse → Fine → Very Fine
```

- **Whole** — raw seeds, the starting point for all grain processing
- **Cracked** — seeds broken open, pre-processed for efficient grinding
- **Gritty** — rough flour, early-game baseline
- **Coarse** — mid-tier flour, meaningfully better nutrition
- **Fine** — high-quality flour, requires investment
- **Very Fine** — premium flour, restricted to Basalt and Create Mill

---

## Tools Overview

### Mortar & Pestle
- **Purpose:** Pre-cracking whole seeds into cracked grain
- **Input:** Whole grain (seeds)
- **Output:** Cracked grain
- **Ceiling:** Cracked only — cannot grind finer
- **Durability:** None (permanent tool)
- **Why use it:** Conserves Quern millstone durability by skipping the cracking pass. Optional but efficient.
- **Secondary uses:** Spices, herbs, and other ingredients (future systems)

---

### Quern
- **Purpose:** Primary manual grinding device, early through late game
- **Accepts:** Cut Millstones (see below)
- **Input:** Any coarseness of grain
- **Output ceiling:** Determined by installed millstone
- **Behavior:** Each pass grinds input one step finer. Re-feed output to continue refining. Stops at millstone ceiling.
- **Millstone wear:** Millstone degrades per use and must be replaced when depleted.
- **Crafting:** Wood slabs + sticks
- **Stone slot:** Right-click Quern with a Cut Millstone to install it. The Quern's grindstone section renders with the texture of the installed stone.

---

### Create Mill (Post-MVP)
- **Purpose:** Powered large-scale grinding, Create mod integration
- **Accepts:** Large Cut Millstones (crafted from 3 small millstone blanks)
- **Power:** Create mechanical network (waterwheels, windmills, etc.)
- **Behavior:** Same pass-based grinding as Quern but automated and high throughput
- **Ceiling:** Determined by installed Large Millstone
- **Note:** Only device capable of Very Fine output using non-Basalt stones. Requires Create mod installed.

---

### Create Millstone (Vanilla Create Block)
- **Purpose:** Create's built-in millstone, treated as a Quern equivalent
- **Ceiling:** Gritty (same as a basic Quern)
- **Wear:** None — no degradation
- **Relationship to Baker's Bounty:** Functional peer to the Quern. Superior for players who have Create (no wear), but cannot exceed Gritty without a BB Mill.

---

## Millstone System

### Crafting Millstones
Millstones are cut at the **vanilla Stonecutter** in a single step:

```
Stone Block → Cut Millstone (small)
```

The stone type used determines:
- **Grinding ceiling** — the finest flour this millstone can produce
- **Durability** — how many grinding operations before it breaks

There is no second crafting step. What you cut is what you get.

For the Create Mill:
```
3x Small Millstone Blank → Large Millstone Blank → Cut Large Millstone
```
*(Large millstone blank is an intermediate crafting step before stonecutting)*

---

### Stone Categories & Properties

| Stone Type | Category | Grinding Ceiling | Durability | Special Properties |
|---|---|---|---|---|
| Stone, Cobblestone, Sandstone, etc. | Soft | Coarse | Low | — |
| Granite, Andesite, Diorite, etc. | Medium | Fine | Medium | — |
| Deepslate | Hard (Vanilla) | Fine | High | — |
| Basalt | Nether | Very Fine | Medium | Also grinds Oinkorn |
| Hard stones (Create Mill only) | Hard (Create) | Very Fine | High | — |

**Key rules:**
- Soft stones cannot produce Fine or Very Fine flour under any circumstances
- Very Fine is only achievable with Basalt (Quern) or Hard stones (Create Mill)
- Basalt is the only stone that can grind Oinkorn — required for Nether food processing
- Deepslate is the premium vanilla non-Basalt option — Fine ceiling with high durability

---

### Millstone Wear & Damage

- Millstones degrade per grinding operation (per unit of grain processed)
- Damage rate is influenced by **how far the input coarseness is from the stone's optimal range** — grinding very coarse grain in a Fine-ceiling stone causes extra wear
- When durability is depleted the millstone breaks and must be replaced
- The Quern block itself is permanent — only the millstone needs replacing

---

## Grinding Workflow Examples

### Early Game (No Nether access)
```
Seeds (Whole)
  → [Mortar & Pestle] → Cracked        (optional, saves Quern durability)
  → [Quern + Soft Millstone] → Gritty/Coarse
```

### Mid Game
```
Seeds
  → [Quern + Medium Millstone] → Gritty → Coarse → Fine
  (re-feed each pass to step down the ladder)
```

### Late Game Vanilla (Nether accessed)
```
Seeds
  → [Quern + Basalt Millstone] → ... → Very Fine
Oinkorn
  → [Quern + Basalt Millstone] → Oinkorn Flour
```

### Late Game with Create
```
Seeds (bulk)
  → [Create Mill + Large Hard Millstone] → any tier up to Very Fine (automated)
```

---

## Quern — Piglin Quern Variant

The **Piglin Quern** is a Basalt Quern variant, thematically tied to Nether content:

- Functionally identical to a Quern with a Basalt millstone installed
- Distinct block with Nether/Piglin visual theming
- Can grind Oinkorn (unique to Basalt stones)
- Intended as the Nether-progression grinding station

*Implementation note: Whether this is a separate block registration or a Quern variant is TBD.*

---

## DataComponent Integration

Millstone items use the existing `DataComponent` tooltip system to display their properties immediately upon cutting. This information is shown in the item tooltip:

```
[Granite Millstone]
Stone Grade: Medium
Grinding Ceiling: Fine
Durability: [current] / [max]
```

The Quern block entity stores:
- Which millstone is currently installed (item reference or stone type enum)
- Current millstone durability remaining
- Used to drive the dynamic grindstone texture rendering on the block model

---

## Relationship to Bread Quality

Flour tier feeds directly into bread quality:

| Flour Tier | Bread Type | Notes |
|---|---|---|
| Gritty | Gritty Flatbread / Hardtack | Survival tier |
| Coarse | Coarse Flatbread / Bread | Mid-tier nutrition |
| Fine | Fine Flatbread / Risen Bread | High nutrition |
| Very Fine | Premium breads (TBD) | Endgame food |

Oinkorn flour feeds into Nether food recipes (Oinkorn bread variants, Piglin-culture foods — details in Nether content design doc).

---

## Implementation Notes for Claude Code

- Millstone item requires a `DataComponent` storing stone category, ceiling tier, and current durability
- Quern block entity requires inventory slot for millstone + grain input/output, plus durability tracking
- Quern block model needs dynamic texture section for installed stone — Thomas owns asset production for stone texture variants
- Stonecutter recipe registration: one recipe per stone type producing the appropriate Cut Millstone item
- Grinding recipes: Quern uses a custom recipe type (existing abstract manual processor base class) checking installed millstone ceiling before processing
- Damage-on-grind: hook into the Quern's processing tick, apply extra damage when input tier is far from stone's optimal range
- Create Mill integration: soft dependency on Create mod, feature only registers if Create is present — use NeoForge's optional dependency system

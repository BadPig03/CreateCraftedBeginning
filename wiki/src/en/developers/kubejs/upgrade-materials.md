---
title: Upgrade Materials
description: Change the items needed to install Airtight Armor and Airtight Handheld Drill upgrades with KubeJS. Look up upgrade IDs and default materials.
editLink: false
pageClass: upgrade-materials
---

# Upgrade Materials {#upgrade-materials}

**Syntax:** `event.set(upgradeId, itemId)` in `CCBEvents.airtightUpgradeMaterials(...)`.

::: info Usage
Change the item needed to install an upgrade on Airtight Armor or the Airtight Handheld Drill.
:::

**Features:**

- Installing an upgrade consumes one item. Creative mode requires no material.
- Changing the material does not affect installed upgrades.

## Parameters {#material-settings}

- `set` requires both the upgrade ID and the material ID.
- Installation matches only the item type.
- If an upgrade is set more than once, the last valid setting wins.
- Upgrades you do not set keep their [default materials](#default-materials).

| Parameter | Accepted value |
| --- | --- |
| `upgradeId` | Full upgrade ID from the [upgrade tables](#default-materials). |
| `itemId` | Full ID of one registered item other than `minecraft:air`. |

## Upgrades and Default Materials {#default-materials}

Each Resistance Upgrade costs one End Alloy by default. To change the material for just one armor piece, use its upgrade ID.

### Airtight Helmet {#airtight-helmet}

| Upgrade | Upgrade ID and Default Material |
| --- | --- |
| Negative Effect Protection Upgrade | `createcraftedbeginning:negative_effect_protection`<br>Material: `createcraftedbeginning:milk_ice_cream` |
| Water Breathing Upgrade | `createcraftedbeginning:water_breathing`<br>Material: `minecraft:nautilus_shell` |
| Goggles Upgrade | `createcraftedbeginning:goggles`<br>Material: `create:goggles` |
| Vision Enhancement Upgrade | `createcraftedbeginning:vision_enhancement`<br>Material: `createcraftedbeginning:amethyst_collector_panel` |
| Auto-Feeding Upgrade | `createcraftedbeginning:auto_feeding`<br>Material: `createcraftedbeginning:chocolate_ice_cream` |
| Resistance Upgrade | `createcraftedbeginning:helmet_resistance`<br>Material: `createcraftedbeginning:end_alloy` |

### Airtight Chestplate {#airtight-chestplate}

| Upgrade | Upgrade ID and Default Material |
| --- | --- |
| Elytra Upgrade | `createcraftedbeginning:elytra`<br>Material: `minecraft:elytra` |
| Creative Flight Upgrade | `createcraftedbeginning:creative_flight`<br>Material: `createcraftedbeginning:breeze_core` |
| Invisibility Upgrade | `createcraftedbeginning:invisibility`<br>Material: `create:cardboard_chestplate` |
| Regeneration Upgrade | `createcraftedbeginning:regeneration`<br>Material: `createcraftedbeginning:golden_ice_cream` |
| Haste Upgrade | `createcraftedbeginning:haste`<br>Material: `create:mechanical_drill` |
| Resistance Upgrade | `createcraftedbeginning:chestplate_resistance`<br>Material: `createcraftedbeginning:end_alloy` |

### Airtight Leggings {#airtight-leggings}

| Upgrade | Upgrade ID and Default Material |
| --- | --- |
| Projectile Deflection Upgrade | `createcraftedbeginning:projectile_deflection`<br>Material: `minecraft:shield` |
| Quick Swimming Upgrade | `createcraftedbeginning:quick_swimming`<br>Material: `create:propeller` |
| Swift Sneak Upgrade | `createcraftedbeginning:swift_sneak`<br>Material: `createcraftedbeginning:amethyst_sound_suppressor` |
| Entity Cramming Protection Upgrade | `createcraftedbeginning:entity_cramming_protection`<br>Material: `create:sturdy_sheet` |
| Blast Protection Upgrade | `createcraftedbeginning:blast_protection`<br>Material: `minecraft:crying_obsidian` |
| Resistance Upgrade | `createcraftedbeginning:leggings_resistance`<br>Material: `createcraftedbeginning:end_alloy` |

### Airtight Boots {#airtight-boots}

| Upgrade | Upgrade ID and Default Material |
| --- | --- |
| Environmental Protection Upgrade | `createcraftedbeginning:environmental_protection`<br>Material: `createcraftedbeginning:aerogel_block` |
| Fall Damage Protection Upgrade | `createcraftedbeginning:fall_damage_protection`<br>Material: `minecraft:slime_block` |
| Jump Enhancement Upgrade | `createcraftedbeginning:jump_enhancement`<br>Material: `create:weighted_ejector` |
| Movement Efficiency Upgrade | `createcraftedbeginning:movement_efficiency`<br>Material: `create:belt_connector` |
| Stomp Upgrade | `createcraftedbeginning:stomp`<br>Material: `create:mechanical_press` |
| Resistance Upgrade | `createcraftedbeginning:boots_resistance`<br>Material: `createcraftedbeginning:end_alloy` |

### Airtight Handheld Drill {#airtight-handheld-drill}

| Upgrade | Upgrade ID and Default Material |
| --- | --- |
| Harvest Optimization Upgrade | `createcraftedbeginning:harvest_optimization`<br>Material: `create:precision_mechanism` |
| Magnet Upgrade | `createcraftedbeginning:magnet`<br>Material: `create:brass_funnel` |
| Experience Conversion Upgrade | `createcraftedbeginning:experience_conversion`<br>Material: `createcraftedbeginning:experience_cluster` |
| Liquid Replacement Upgrade | `createcraftedbeginning:liquid_replacement`<br>Material: `create:mechanical_pump` |
| Aerogel Protection Upgrade | `createcraftedbeginning:aerogel_protection`<br>Material: `createcraftedbeginning:aerogel_block` |
| Ore Vision Upgrade | `createcraftedbeginning:ore_vision`<br>Material: `createcraftedbeginning:amethyst_convex_lens` |

Filter Mode, Container Breaking, Outline Display, and Attack Mode come with the drill and require no installation materials.

## Examples {#examples}

Save this script in `kubejs/startup_scripts/` and restart the game or server. Running `/reload` alone does not update upgrade materials.

```js
CCBEvents.airtightUpgradeMaterials(event => {
    // Use an iron block instead of a Brass Funnel to install the Airtight Handheld Drill's Magnet Upgrade.
    event.set('createcraftedbeginning:magnet', 'minecraft:iron_block')
})
```

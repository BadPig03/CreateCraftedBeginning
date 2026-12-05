---
title: Upgrade Materials
description: Change the items needed to install Airtight Armor and Airtight Handheld Drill upgrades with KubeJS. Look up upgrade IDs and default materials.
editLink: false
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

### Airtight Helmet {#airtight-helmet}

| Upgrade | Upgrade ID and Default Material |
| --- | --- |
| Effects Protection Upgrade | `createcraftedbeginning:effects_protection`<br>Material: `minecraft:milk_bucket` |
| Water Breathing Upgrade | `createcraftedbeginning:water_breathing`<br>Material: `create:copper_diving_helmet` |
| Goggles Upgrade | `createcraftedbeginning:goggles`<br>Material: `create:goggles` |
| Vision Upgrade | `createcraftedbeginning:vision`<br>Material: `createcraftedbeginning:amethyst_crystal_sheet` |
| Spectral Upgrade | `createcraftedbeginning:spectral`<br>Material: `minecraft:spectral_arrow` |
| Resistance Upgrade | `createcraftedbeginning:helmet_resistance`<br>Material: `minecraft:netherite_helmet` |

### Airtight Chestplate {#airtight-chestplate}

| Upgrade | Upgrade ID and Default Material |
| --- | --- |
| Elytra Upgrade | `createcraftedbeginning:elytra`<br>Material: `minecraft:elytra` |
| Creative Flight Upgrade | `createcraftedbeginning:creative_flight`<br>Material: `createcraftedbeginning:gas_canister_pack` |
| Invisibility Upgrade | `createcraftedbeginning:invisibility`<br>Material: `create:cardboard_chestplate` |
| Regeneration Upgrade | `createcraftedbeginning:regeneration`<br>Material: `minecraft:enchanted_golden_apple` |
| Haste Upgrade | `createcraftedbeginning:haste`<br>Material: `create:mechanical_drill` |
| Resistance Upgrade | `createcraftedbeginning:chestplate_resistance`<br>Material: `minecraft:netherite_chestplate` |

### Airtight Leggings {#airtight-leggings}

| Upgrade | Upgrade ID and Default Material |
| --- | --- |
| Projectile Deflection Upgrade | `createcraftedbeginning:projectile_deflection`<br>Material: `minecraft:shield` |
| Quick Swimming Upgrade | `createcraftedbeginning:quick_swimming`<br>Material: `minecraft:axolotl_bucket` |
| Swift Sneak Upgrade | `createcraftedbeginning:swift_sneak`<br>Material: `minecraft:soul_sand` |
| Cramming Protection Upgrade | `createcraftedbeginning:cramming_protection`<br>Material: `minecraft:minecart` |
| Blast Resistance Upgrade | `createcraftedbeginning:blast_resistance`<br>Material: `minecraft:respawn_anchor` |
| Resistance Upgrade | `createcraftedbeginning:leggings_resistance`<br>Material: `minecraft:netherite_leggings` |

### Airtight Boots {#airtight-boots}

| Upgrade | Upgrade ID and Default Material |
| --- | --- |
| Environmental Damage Protection Upgrade | `createcraftedbeginning:environmental_damage_protection`<br>Material: `minecraft:armadillo_scute` |
| Fall Protection Upgrade | `createcraftedbeginning:fall_protection`<br>Material: `minecraft:slime_block` |
| Jump Strength Upgrade | `createcraftedbeginning:jump_strength`<br>Material: `minecraft:rabbit_foot` |
| Movement Efficiency Upgrade | `createcraftedbeginning:movement_efficiency`<br>Material: `minecraft:saddle` |
| Step Height Upgrade | `createcraftedbeginning:step_height`<br>Material: `minecraft:wind_charge` |
| Resistance Upgrade | `createcraftedbeginning:boots_resistance`<br>Material: `minecraft:netherite_boots` |

### Airtight Handheld Drill {#airtight-handheld-drill}

| Upgrade | Upgrade ID and Default Material |
| --- | --- |
| Harvest Optimization Upgrade | `createcraftedbeginning:harvest_optimization`<br>Material: `create:precision_mechanism` |
| Magnet Upgrade | `createcraftedbeginning:magnet`<br>Material: `minecraft:hopper` |
| Experience Conversion Upgrade | `createcraftedbeginning:experience_conversion`<br>Material: `minecraft:echo_shard` |
| Liquid Replacement Upgrade | `createcraftedbeginning:liquid_replacement`<br>Material: `minecraft:sponge` |

Filter Mode, Break Containers, Outline Display, Attack Mode, and Aerogel Protection Layer come with the drill and require no installation materials.

## Examples {#examples}

```js
CCBEvents.airtightUpgradeMaterials(event => {
    // Use an iron block instead of a hopper to install the Airtight Handheld Drill's Magnet Upgrade.
    event.set('createcraftedbeginning:magnet', 'minecraft:iron_block')
})
```

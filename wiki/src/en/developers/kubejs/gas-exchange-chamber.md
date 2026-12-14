---
title: Gas Exchange Chamber
description: "Gas Exchange Chamber KubeJS recipes: gas injection and extraction for items and fluids."
editLink: false
---

# Gas Exchange Chamber {#gas-exchange-chamber}

**Syntax:** `gas_injection(output, inputs[])`, `gas_extraction(outputs[], input)`

::: info Usage
The Gas Exchange Chamber processes items on a Belt or Depot. Recipes involving fluids use a Basin.
:::

**Features:**

- Injection consumes gas from the chamber. The gas ingredient supports [gas tags and pressure conditions](./gas-inputs-and-outputs.md).
- Extraction stores the gas output in the Gas Exchange Chamber. The output requires a specific gas ID.
- Supports [chance-based item outputs](./item-outputs.md#chance).

## Operating mode and recipe {#exchange-mode}

| Operating mode | Injection                 | Extraction                |
|----------------|---------------------------|---------------------------|
| Recipe         | `gas_injection(...)`      | `gas_extraction(...)`     |
| Inputs         | 1 item or fluid and 1 gas | 1 item or fluid           |
| Outputs        | 1 item or fluid           | 1 item or fluid and 1 gas |

To inject gas directly into a placed block, see [Block Gas Injection](./block-gas-injection.md).

## Examples {#recipe}

```js
ServerEvents.recipes(event => {
    const ccb = event.recipes.createcraftedbeginning

    // 1 dirt + 2000 GU moist air → 1 mud
    ccb.gas_injection('minecraft:mud', [
        'minecraft:dirt',
        CCBGas.of('createcraftedbeginning:moist_air', 2000)
    ]).id('tutorial:injection_mud')

    // 200 mB water + 75 GU ultrawarm air → 100 mB lava
    ccb.gas_injection(Fluid.of('minecraft:lava', 100), [
        Fluid.of('minecraft:water', 200),
        CCBGas.of('createcraftedbeginning:ultrawarm_air', 75)
    ]).id('tutorial:injection_fluid')

    // 1 sapling of any type + 50 GU moist air
    // → 1 block of acacia leaves (50% chance)
    ccb.gas_injection(
        CCBItem.of('minecraft:acacia_leaves').withChance(0.5),
        [
            Ingredient.of('#minecraft:saplings'),
            CCBGas.of('createcraftedbeginning:moist_air', 50)
        ]
    ).id('tutorial:injection_chance')

    // 1 moss block → 1 dirt + 1000 GU moist air
    ccb.gas_extraction([
        'minecraft:dirt',
        CCBGas.of('createcraftedbeginning:moist_air', 1000)
    ], 'minecraft:moss_block')
        .id('tutorial:extraction_moss')

    // 1 red mushroom block → 1 red mushroom + 500 GU spore air
    // Maximum chamber pressure before each extraction: 50,000 Pa.
    ccb.gas_extraction([
        'minecraft:red_mushroom',
        CCBGas.of('createcraftedbeginning:spore_air', 500)
    ], 'minecraft:red_mushroom_block')
        .maximumPressure(50000)
        .id('tutorial:extraction_mushroom')
})
```

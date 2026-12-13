---
title: Gas Exchange Chamber
description: Gas Exchange Chamber KubeJS recipe examples for items, fluids and chance-based outputs.
editLink: false
---

# Gas Exchange Chamber {#gas-injection}

**Syntax:** `gas_injection(output, inputs[])`

::: info Usage
The Gas Exchange Chamber processes items on a Belt or Depot. Recipes involving fluids use a Basin.
:::

**Features:**

- Takes one item or fluid ingredient and one gas ingredient.
- Produces one item or fluid result.
- Supports [gas tags and pressure conditions](./gas-inputs-and-outputs.md) and [chance-based item outputs](./item-outputs.md#chance).

To inject gas directly into a placed block, see [Block Gas Injection](./block-gas-injection.md).

As of v0.2.0, use `createcraftedbeginning:gas_exchange_chamber` for the block or item in scripts. Keep using `gas_injection()` for recipes.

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
    ccb.gas_injection(CCBItem.of('minecraft:acacia_leaves').withChance(0.5), [
        Ingredient.of('#minecraft:saplings'),
        CCBGas.of('createcraftedbeginning:moist_air', 50)
    ]).id('tutorial:injection_chance')
})
```

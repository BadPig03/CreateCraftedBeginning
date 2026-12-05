---
title: Chilled Mixing
description: "Chilled Mixing KubeJS recipes: mix items and fluids and set processing time."
editLink: false
---

# Chilled Mixing {#chilled-mixing}

**Syntax:** `chilled_mixing(outputs[], inputs[])`

::: info Usage
The Mechanical Mixer processes items and fluids at low temperature when a chilled Breeze Cooler sits beneath the basin.
:::

**Features:**

- Both inputs and outputs can mix items and fluids. Each list needs at least one entry.
- Inputs: up to 64 item and 2 fluid entries. Outputs: up to 4 item and 2 fluid entries.
- `.processingTime(ticks)` sets the base processing time in ticks. Use a positive integer. If omitted, the mixer uses its default timing.
- Supports [chance-based item outputs](./item-outputs.md#chance).

## Examples {#recipe}

```js
ServerEvents.recipes(event => {
    const ccb = event.recipes.createcraftedbeginning

    // 1 clay ball + 100 mB water → 1 snowball
    ccb.chilled_mixing([
        'minecraft:snowball'
    ], [
        'minecraft:clay_ball',
        Fluid.of('minecraft:water', 100)
    ]).processingTime(120)
        .id('tutorial:chilled_snowball')

    // 1 clay block + 100 mB water
    // → 2 clay balls (50% chance each) + 50 mB water
    ccb.chilled_mixing([
        CCBItem.of('minecraft:clay_ball', 2).withChance(0.5),
        Fluid.of('minecraft:water', 50)
    ], [
        'minecraft:clay',
        Fluid.of('minecraft:water', 100)
    ]).id('tutorial:chilled_clay')
})
```

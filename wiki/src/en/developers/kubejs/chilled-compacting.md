---
title: Chilled Compacting
description: "Chilled Compacting KubeJS recipes: items, fluids and chance-based outputs."
editLink: false
---

# Chilled Compacting {#chilled-compacting}

**Syntax:** `chilled_compacting(outputs[], inputs[])`

::: info Usage
The Mechanical Press compacts items and fluids at low temperature when a chilled Breeze Cooler sits beneath the basin.
:::

**Features:**

- Both inputs and outputs can mix items and fluids. Each list needs at least one entry.
- Inputs: up to 64 item and 2 fluid entries. Outputs: up to 4 item and 2 fluid entries.
- Supports [chance-based item outputs](./item-outputs.md#chance).

## Examples {#recipe}

```js
ServerEvents.recipes(event => {
    const ccb = event.recipes.createcraftedbeginning

    // 2 clay balls + 50 mB water → 1 clay block
    ccb.chilled_compacting([
        'minecraft:clay'
    ], [
        'minecraft:clay_ball',
        'minecraft:clay_ball',
        Fluid.of('minecraft:water', 50)
    ]).id('tutorial:chilled_compacting_clay')

    // 1000 mB lava → 1 magma block
    ccb.chilled_compacting([
        'minecraft:magma_block'
    ], [
        Fluid.of('minecraft:lava', 1000)
    ]).id('tutorial:chilled_compacting_magma')
})
```

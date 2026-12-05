---
title: Breeze Cooler
description: "Breeze Cooler KubeJS coolant recipes: add cooling time with items or fluids."
editLink: false
---

# Breeze Cooler {#breeze-cooler}

**Syntax:** `cooling(input, coolingTicks)`

::: info Usage
Use items or fluids as coolant to keep machines chilled.
:::

**Features:**

- Takes one item or fluid ingredient.
- `coolingTicks` sets the cooling time per use in ticks. Use a positive integer.

## Examples {#recipe}

```js
ServerEvents.recipes(event => {
    const ccb = event.recipes.createcraftedbeginning

    // 1 amethyst shard → add 300 ticks of cooling
    ccb.cooling('minecraft:amethyst_shard', 300)
        .id('tutorial:cooling_item')

    // 100 mB of water → add 80 ticks of cooling
    ccb.cooling(Fluid.of('minecraft:water', 100), 80)
        .id('tutorial:cooling_fluid')
})
```

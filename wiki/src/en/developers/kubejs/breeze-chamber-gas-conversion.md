---
title: Breeze Chamber Gas Conversion
description: "Breeze Chamber KubeJS gas conversion recipes: energization in gale state and dissipation in ill state."
editLink: false
---

# Breeze Chamber Gas Conversion {#breeze-chamber-gas-conversion}

**Syntax:** `energization(gasOutput, gasInput)`, `dissipation(gasOutput, gasInput)`

::: info Usage
The Breeze Chamber draws gas from the Airtight Tank below and converts it according to its current state.
:::

**Features:**

- Takes one gas ingredient.
- Produces one gas output with a specific gas ID.
- Use `CCBGas.of(...)` to set the gas type and amount per batch in GU.
- The input supports [gas tags and pressure conditions](./gas-inputs-and-outputs.md).

## State and recipe {#gas-conversion}

| Chamber state | Recipe used                      |
|---------------|----------------------------------|
| Gale          | Energization `energization(...)` |
| Ill           | Dissipation `dissipation(...)`   |
| Calm          | No gas conversion                |

## Examples {#recipe}

These examples assume that `tutorial:violet_air` (Violet Air) and `tutorial:energized_violet_air` (Energized Violet Air) are already registered.

```js
ServerEvents.recipes(event => {
    const ccb = event.recipes.createcraftedbeginning
    const violetAir = 'tutorial:violet_air'
    const energizedVioletAir = 'tutorial:energized_violet_air'

    // 100 GU Violet Air → 90 GU Energized Violet Air
    // Before each conversion, pressure in the Airtight Tank below must be at least 1,000,000 Pa.
    ccb.energization(
        CCBGas.of(energizedVioletAir, 90),
        CCBGas.of(violetAir, 100).minimumPressure(1000000)
    ).id('tutorial:energization')

    // 100 GU Energized Violet Air → 80 GU Violet Air
    ccb.dissipation(
        CCBGas.of(violetAir, 80),
        CCBGas.of(energizedVioletAir, 100)
    ).id('tutorial:dissipation')
})
```

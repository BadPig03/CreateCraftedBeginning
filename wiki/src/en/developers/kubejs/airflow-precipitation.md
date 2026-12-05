---
title: Airflow Precipitation
description: "Airflow Precipitation KubeJS recipes: gas inputs, mixed outputs and processing time."
editLink: false
---

# Airflow Precipitation {#airflow-precipitation}

**Syntax:** `airflow_precipitation(outputs[], gasInput)`

::: info Usage
In its gale state, the Breeze Chamber continuously consumes gas from the Airtight Basin below to produce items or fluids.
:::

**Features:**

- Takes one gas ingredient.
- Outputs can mix up to 9 item entries and 2 fluid entries. Pass `[]` for an empty output list.
- `.processingTime(ticks)` sets the processing time in ticks. Use a positive integer. If omitted, processing takes 40 ticks.
- Supports [gas tags](./gas-tags.md) and [chance-based item outputs](./item-outputs.md#chance). Airflow precipitation does not use pressure conditions.

## Examples {#recipe}

```js
ServerEvents.recipes(event => {
    const ccb = event.recipes.createcraftedbeginning

    // 300 GU energized natural air → 2 clay balls (25% chance each)
    // + 100 mB water
    ccb.airflow_precipitation([
        CCBItem.of('minecraft:clay_ball', 2).withChance(0.25),
        Fluid.of('minecraft:water', 100)
    ], CCBGas.of('createcraftedbeginning:energized_natural_air', 300))
        .processingTime(30)
        .id('tutorial:airflow_natural')
})
```

---
title: Breeze Chamber Feeding
description: "Breeze Chamber KubeJS feeding recipes: set wind time, state and return items."
editLink: false
---

# Breeze Chamber Feeding {#breeze-chamber}

**Syntax:** `wind_charging(input)`

::: info Usage
Use items or fluids to change the wind time and state of the Breeze Chamber.
:::

**Features:**

- Takes one item or [fluid ingredient](#fluid-feeding).
- Choose one [feeding effect](#feeding-effect) per recipe. Item recipes can also specify just a [return item](#recipe-options).

## Feeding effects {#feeding-effect}

Use a positive integer for `ticks`.

| Method                 | Effect                                                          |
|------------------------|-----------------------------------------------------------------|
| `.addWind(ticks)`      | Adds up to 2147483647 ticks of wind.                            |
| `.subtractWind(ticks)` | Subtracts up to 2147483648 ticks of wind.                       |
| `.clearIll()`          | Clears the ill state and restores calm in non-creative states.  |
| `.cycleCreative()`     | Cycles between calm, creative gale and creative ill. Items only. |

## Fluid feeding {#fluid-feeding}

- Pass `Fluid.of(fluidId, amount)` as `input`. Specify `amount` in mB per batch.
- Choose one effect: `.addWind(ticks)`, `.subtractWind(ticks)` or `.clearIll()`.

## Return items and recipe priority {#recipe-options}

- For item recipes, use `.returnItem(item)` to set a return item with a chance of 1. Used alone, it leaves the feeding effect unchanged.
- Use `.priority(value)` to set the priority to an integer in $[-2147483648, 2147483647]$. The default is 0. Higher values take precedence.

## Feeding tags {#default-wind}

- Item tag `createcraftedbeginning:wind_charging_excluded`: disable the default feeding effect for items.
- Item tag `createcraftedbeginning:wind_charging_containers`: add empty containers.
- Fluid tag `createcraftedbeginning:wind_charging_fluid_excluded`: disable automatic feeding effects for fluids.

## Examples {#recipe}

```js
ServerEvents.recipes(event => {
    const ccb = event.recipes.createcraftedbeginning

    // 1 Builder's Tea → return 1 glass bottle without changing the feeding effect
    ccb.wind_charging('create:builders_tea')
        .returnItem('minecraft:glass_bottle')
        .priority(10)
        .id('tutorial:wind_builders_tea')

    // 250 mB of Honey → add 800 ticks of wind
    ccb.wind_charging(Fluid.of('create:honey', 250))
        .addWind(800)
        .id('tutorial:wind_honey')

    // 1 rotten flesh → subtract 100 ticks of wind
    ccb.wind_charging('minecraft:rotten_flesh')
        .subtractWind(100)
        .id('tutorial:wind_rotten_flesh')

    // 1 milk bucket → clear the ill state
    ccb.wind_charging('minecraft:milk_bucket')
        .clearIll()
        .id('tutorial:wind_clear_ill')

    // 1 Creative Ice Cream → cycle between calm, creative gale and creative ill
    ccb.wind_charging('createcraftedbeginning:creative_ice_cream')
        .cycleCreative()
        .id('tutorial:wind_cycle_creative')
})

ServerEvents.tags('item', event => {
    // Add Rabbit Stew to the feeding exclusion tag
    event.add('createcraftedbeginning:wind_charging_excluded', 'minecraft:rabbit_stew')
})
```

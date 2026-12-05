---
title: Bulk Chilling
description: "Bulk Chilling KubeJS recipes: item ingredients, item tags and chance-based outputs."
editLink: false
---

# Bulk Chilling {#chilling}

**Syntax:** `chilling(outputs[], input)`

::: info Usage
An Encased Fan chills items in bulk when its airflow passes through a chilled Breeze Cooler.
:::

**Features:**

- Takes one item ingredient.
- Produces 1 to 12 item outputs.
- Supports [chance-based item outputs](./item-outputs.md#chance).

## Examples {#recipe}

```js
ServerEvents.recipes(event => {
    const ccb = event.recipes.createcraftedbeginning

    // 1 stone ingredient → 1 cobblestone
    ccb.chilling([
        'minecraft:cobblestone'
    ], Ingredient.of('#c:stones'))
        .id('tutorial:chilling_stone')

    // 1 clay block → 2 snowballs (50% chance each) + 1 clay ball
    ccb.chilling([
        CCBItem.of('minecraft:snowball', 2).withChance(0.5),
        'minecraft:clay_ball'
    ], 'minecraft:clay')
        .id('tutorial:chilling_clay')
})
```

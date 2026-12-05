---
title: Item Outputs
description: Set recipe item counts and output chances with CCBItem.
editLink: false
---

# Item Outputs {#item-outputs}

**Syntax:** `CCBItem.of(item)` or `CCBItem.of(item, count)`

**Parameters:**

- `item`: a specific item ID or a stack created with `Item.of(...)`.
- `count`: the output count.

## Output Chance {#chance}

- `.withChance(p)` checks each item independently, using probability `p`.
- `p` accepts numbers in $(0, 1]$, including decimals. The default is 1.

## Examples {#examples}

```js
// 1 iron nugget, guaranteed
const ironNugget = CCBItem.of('minecraft:iron_nugget')

// Each of the two clay balls has a separate 25% chance, so the recipe produces 0, 1 or 2
const clayBalls = CCBItem.of('minecraft:clay_ball', 2).withChance(0.25)
```

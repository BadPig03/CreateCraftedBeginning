---
title: Airtight Armor
description: "Airtight Armor KubeJS settings: set gas consumption by piece, elytra boost, and effect protection for each gas."
editLink: false
---

# Airtight Armor {#airtight-armor}

**Syntax:** `event.add(gas, settings)` or `event.modify(gas, changes)` in `CCBEvents.airtightArmorsHandler(...)`.

::: info Usage
With the matching upgrades enabled and a gas supply, the Airtight Helmet can block status effects and the Airtight Chestplate can boost you while gliding.
:::

**Features:**

- Use a specific registered gas ID for `gas`.
- `add` registers one [parameter set](#armor-settings) per gas; `modify` edits that set.
- Only gases enabled for equipment can power the armor.

To look up or change the items required to install upgrades, see [Upgrade Materials](./upgrade-materials.md).

## Parameters {#armor-settings}

- All four gas cost multipliers and the elytra boost multiplier must be finite, non-negative numbers. Decimals are allowed.
- `add` requires all four gas cost multipliers, the boost multiplier, and the protection callback.
- `modify` requires at least one multiplier or the callback. Omitted settings keep their current values.

| Parameter               | Effect                                                                                                                                                 | If the gas has no registered armor settings      |
|-------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------|--------------------------------------------------|
| `consumption`           | Base gas cost multipliers for `helmet`, `chestplate`, `leggings`, and `boots`                                                                          | 1 for each piece                                 |
| `elytraBoostMultiplier` | Scales the speed gained per boost                                                                                                                      | 0.5                                              |
| `canCureEffect`         | Receives the incoming `MobEffectInstance`. Returning `true` lets the helmet block it if the protection upgrade is enabled and enough gas is available. | Blocks only harmful effects that milk can remove |

## Examples {#recipe}

Set the helmet cost multiplier to 0.8 without changing the other armor pieces or elytra boost.

```js
CCBEvents.airtightArmorsHandler(event => {
    event.modify('createcraftedbeginning:steam', {
        consumption: { helmet: 0.8 }
    })
})
```

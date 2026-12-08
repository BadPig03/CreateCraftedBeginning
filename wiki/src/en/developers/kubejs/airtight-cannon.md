---
title: Airtight Cannon
description: "Airtight Cannon KubeJS settings: configure wind charge damage, gas consumption, appearance, and effects per gas."
editLink: false
---

# Airtight Cannon {#airtight-cannon}

**Syntax:** `event.add(gas, settings)` or `event.modify(gas, changes)` in `CCBEvents.airtightCannonHandler(...)`.

::: info Usage
The Airtight Cannon uses gas from canisters to fire wind charges.
:::

**Features:**

- Use a specific registered gas ID for `gas`.
- `add` registers one [parameter set](#cannon-settings) per gas; `modify` edits that set.
- The cannon accepts every gas in canister supply order.
- <span id="balloon-effects"></span><span id="balloon-example"></span>Normal balloons use the trail and burst callbacks set by `add`. For effects that change with ambient pressure, see [Cannon Balloon Effects](./cannon-balloon-effects.md).

To set allowed flare types and weather effects by dimension, see [Weather Flares](./weather-flares.md).

## Parameters {#cannon-settings}

- All parameters and [callbacks](#callbacks) are optional in `add`.
- `modify` accepts only `consumptionMultiplier`. All other settings and callbacks keep their current values.

| Parameter               | Effect                                            | Accepted values                                                                                                                                              | Default                                                 |
|-------------------------|---------------------------------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------|---------------------------------------------------------|
| `directHitDamage`       | Wind charge direct-hit damage                     | A non-negative number; decimals are allowed                                                                                                                  | 1 point                                                 |
| `consumptionMultiplier` | Multiplier on the base gas cost                   | A non-negative number; decimals are allowed                                                                                                                  | 1                                                       |
| `modelType`             | Selects the wind charge model.                    | `CORE_ONLY`: core alone;<br/> `WITH_WIND`: adds horizontal wind rings;<br/> `WITH_WIND_ROTATED`: tilts the inner and outer rings 45° in opposite directions. | `CORE_ONLY`                                             |
| `animationType`         | Selects the wind charge animation.                | `ONLY_CORE`: only the core rotates;<br/> `WITH_WIND_Y` or `WITH_WIND_Z`: the rings also rotate around the Y or Z axis, respectively.                         | `ONLY_CORE`                                             |
| `rotationMultiplier`    | Rotation speed; the sign determines the direction | Decimals are allowed                                                                                                                                         | 1                                                       |
| `texture`               | Selects the wind charge texture.                  | A resource ID with the `textures/` path and the `.png` extension.                                                                                            | `minecraft:textures/entity/projectiles/wind_charge.png` |

## Callbacks {#callbacks}

- `icon(level)` returns an item ID for the gas icon on the cannon. Omit it to show the vanilla wind charge icon. An unregistered item ID displays a barrier icon.
- `particles(level, pos, velocity)` draws the flight trail on the client. Omit it for no trail particles.
- `explode(level, pos, context)` replaces the default burst. `context.projectile()` returns the entity that caused the burst (a wind charge or balloon). `context.effectMultiplier()` returns the effect multiplier.
- `afterExplode(level, pos, context)` adds an effect on the server after the default burst.
- Use at most one of `explode` and `afterExplode`. Omit both to use the default burst.
- `text(cannon, context, tooltip, flag)` adds tooltip text for the displayed gas. Use `tooltip.add(...)` to add text.

## Examples {#recipe}

These examples assume that `tutorial:violet_air` (Violet Air) is already registered.

```js
CCBEvents.airtightCannonHandler(event => {
    // Violet Air: 4 direct-hit damage and 80% of the base gas cost.
    event.add('tutorial:violet_air', {
        directHitDamage: 4,
        consumptionMultiplier: 0.8
    })

    // Change only Ultrawarm Air's gas cost multiplier to 0.6.
    event.modify('createcraftedbeginning:ultrawarm_air', {
        consumptionMultiplier: 0.6
    })
})
```

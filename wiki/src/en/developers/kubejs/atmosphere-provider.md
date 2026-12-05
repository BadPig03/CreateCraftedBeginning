---
title: Atmospheric Intake and Pressure
description: "Atmosphere KubeJS settings: set the gas available at open pipe ends and the local ambient pressure."
editLink: false
---

# Atmospheric Intake and Pressure {#atmosphere-provider}

**Syntax:** `event.add(id, settings)` in `CCBEvents.atmosphereProvider(...)`.

::: info Usage
Choose what gas an open pipe end can draw and set ambient pressure based on the dimension, coordinates, or block.
:::

**Features:**

- Use a unique rule ID for `id`, such as `tutorial:high_altitude`.
- A rule can set the [atmospheric gas and ambient pressure](#atmosphere-settings) together or separately.
- Atmospheric composition determines the gas drawn. Ambient pressure is used for intake and exhaust.

## Parameters {#atmosphere-settings}

- `add` requires at least one of `composition` and `pressurePa`.
- Different rules can supply gas and pressure. See [Lookup Rules](#atmosphere-rules).

| Parameter | Effect | Accepted values |
| --- | --- | --- |
| `priority` | Sets the rule priority | An integer in $[-2147483648, 2147483647]$. Defaults to 0. |
| `composition(level, pos)` | Selects the gas available for intake at this position | The callback returns a specific registered gas ID or `null`. Returning `createcraftedbeginning:empty` supplies no gas. |
| `pressurePa(level, pos)` | Sets ambient pressure at this position. Effective pressure is capped at 2,400,000 Pa. | The callback returns an integer in $[0, 9007199254740991]$ (in Pa) or `null`. Returning 0 sets zero pressure. |

## Lookup Rules {#atmosphere-rules}

- Lookup order: Higher `priority` runs first. Ties are resolved by full rule ID in ascending lexicographic order.
- Result selection: Gas and pressure each use the first valid result. If a rule omits a callback or returns `null`, lookup continues for that field alone. If no rule supplies a result, the built-in rule applies.
- At a stationary pipe, both callbacks use the block immediately outside the opening as `pos`. On a moving structure, `pos` depends on the callback:

| Callback | Query position on a moving structure |
| --- | --- |
| `composition` | The source block the pipe finds, such as a bubble column.<br/>If it finds no non-air block, it uses the world coordinates just outside the opening. |
| `pressurePa` | Always uses the world coordinates just outside the opening. |

## Examples {#recipe}

This example assumes that `tutorial:thin_air` (Thin Air) is already registered.

```js
CCBEvents.atmosphereProvider(event => {
    const isHighAltitude = (level, pos) => {
        const dimension = level.getDimension().toString()
        return dimension === 'minecraft:overworld' && pos.getY() >= 160
    }

    // In the Overworld at Y ≥ 160, set pressure to 60,000 Pa. Air blocks supply Thin Air; other blocks change only the pressure. Elsewhere, keep the existing rules.
    event.add('tutorial:high_altitude', {
        priority: 100,
        composition: (level, pos) => {
            if (isHighAltitude(level, pos) && level.getBlockState(pos).isAir()) {
                return 'tutorial:thin_air'
            }

            return null
        },
        pressurePa: (level, pos) => isHighAltitude(level, pos) ? 60000 : null
    })
})
```

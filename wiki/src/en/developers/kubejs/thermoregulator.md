---
title: Thermoregulator
description: "Thermoregulator KubeJS settings: set the temperature contribution per block by ID, state properties, or tag."
editLink: false
---

# Thermoregulator {#thermoregulator}

**Syntax:** `event.add(selector, temperature)` in `CCBEvents.airtightThermoregulatorHandler(...)`.

::: info Usage
The Airtight Reactor Kettle and Airtight Fractionation Tower add up the temperature contributions from the 3×3 area beneath them to check recipe temperature requirements.
:::

**Features:**

- Set the temperature contribution per matching block. Blocks without a matching script rule keep their usual heating or cooling effect.

## Parameters {#thermoregulator-settings}

- `add` requires both `selector` and `temperature`.
- When sampled, the `temperature` callback receives the world (`level`), block position (`pos`) and current block state (`state`). Return a finite number or a temperature name.

| Parameter | Effect | Accepted values |
| --- | --- | --- |
| `selector` | Selects the blocks the rule applies to | [Block ID, block ID with state properties, or block tag](#selectors) |
| `temperature` | Sets the temperature contribution per block | Finite number (decimals allowed), [temperature name](#temperature), or callback |

### Block selectors {#selectors}

- Only the state properties listed in `[...]` need to match.
- Priority, highest first: block ID with state properties → plain block ID → block tag.
- Register each selector only once. If different selectors of the same kind match the same block state, the last one registered applies.

| Syntax | Matches |
|---|---|
| `minecraft:furnace` | Any furnace |
| `minecraft:furnace[lit=true]` | Lit furnaces, regardless of facing |
| `#minecraft:planks` | Blocks tagged `minecraft:planks` |

### Temperature contribution {#temperature}

- Positive values heat and negative values cool; their contributions can offset each other.
- A block with a contribution of 0 neither heats nor cools.

| Temperature name | Contribution per block |
|---|---:|
| `superchilled` | -3 |
| `chilled` | -1 |
| `none` | 0 |
| `heated` | +1 |
| `superheated` | +3 |

## Examples {#recipe}

```js
CCBEvents.airtightThermoregulatorHandler(event => {
    // Each lit furnace contributes +1.
    event.add('minecraft:furnace[lit=true]', 'heated')
    // Packed ice contributes -0.5 per block.
    event.add('minecraft:packed_ice', -0.5)
    // An amethyst block adds +3 with a redstone signal and 0 without one.
    event.add('minecraft:amethyst_block', (level, pos, state) => {
        return level.hasNeighborSignal(pos) ? 'superheated' : 'none'
    })
})
```

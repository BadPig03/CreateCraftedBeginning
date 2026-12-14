---
title: Block Gas Injection
description: "Gas Exchange Chamber KubeJS settings: replace a block or change its state based on the block and gas used."
editLink: false
---

# Block Gas Injection {#block-injection}

**Syntax:** `event.add(selector, gas, result)` in `CCBEvents.blockGasInjectionHandler(...)`.

::: info Usage
Place the Gas Exchange Chamber two blocks above the target block, leaving one empty space between them.
:::

**Features:**

- Set the [injection result](#result) for matching blocks. Replace the block or change its state.
- For a block that accepts several gases, set the amount and result separately for each gas.
- `gas` supports [gas tags and pressure conditions](./gas-inputs-and-outputs.md).
- Block gas injection requires no recipe and does not appear in JEI.

For item and fluid injection and extraction recipes, see [Gas Exchange Chamber](./gas-exchange-chamber.md).

## Parameters {#block-injection-settings}

- `add` requires `selector`, `gas` and `result`.
- Neither the input nor the resulting block can be air or have a block entity.
- Only rules matching the gas type, amount and pressure apply.

| Parameter | Effect | Accepted values |
| --- | --- | --- |
| `selector` | Selects the blocks the rule applies to | [Block ID, block ID with state properties, or block tag](#selectors) |
| `gas` | Sets the gas and amount consumed per injection | `CCBGas.of(gas, amount)`, with the amount in GU |
| `result` | Sets the injection result | Block ID, block ID with state properties, or [callback](#result) |

### Block selectors {#selectors}

- Only the state properties listed in `[...]` need to match.
- Priority, highest first: block ID with state properties → plain block ID → rule registered by a mod → block tag.
- You can register the same selector more than once. If several rules of the same kind match, the last one registered applies.

| Syntax | Matches |
| --- | --- |
| `minecraft:farmland` | Any farmland |
| `minecraft:farmland[moisture=0]` | Farmland with a moisture level of 0 |
| `#minecraft:planks` | Blocks tagged `minecraft:planks` |

### Injection result {#result}

- A plain block ID uses the default state. For example, `minecraft:farmland` starts at moisture level 0. Use `minecraft:farmland[moisture=7]` to set it to 7.
- The `result` callback receives the current block state (`state`). Return a block ID, a block ID with state properties, or a new block state.
- If the callback returns `null` or the original state, the chamber does not start, consume gas or try another rule.

| Method | Effect |
| --- | --- |
| `state.getId()` | Returns the block ID |
| `state.getValue(name)` | Returns the property value as a string |
| `state.with(name, value)` | Returns a new state with only the specified property changed |

## Examples {#recipe}

```js
CCBEvents.blockGasInjectionHandler(event => {
    const moistAir = 'createcraftedbeginning:moist_air'

    // 1 dirt + 2000 GU moist air → 1 mud
    event.add(
        'minecraft:dirt',
        CCBGas.of(moistAir, 2000),
        'minecraft:mud'
    )

    // 1 farmland block + 500 GU moist air → +1 moisture (up to 7)
    event.add(
        'minecraft:farmland',
        CCBGas.of(moistAir, 500),
        state => {
            const moisture = Number(state.getValue('moisture'))
            return moisture >= 7 ? null : state.with('moisture', moisture + 1)
        }
    )
})
```

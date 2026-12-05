---
title: Gas Inputs and Outputs
description: Set recipe gas types, amounts and pressure conditions with CCBGas.
editLink: false
---

# Gas Inputs and Outputs {#gas-inputs-and-outputs}

**Syntax:** `CCBGas.of(gas, amount)`

- **Inputs:** Use a specific gas ID or a [gas tag](./gas-tags.md). Pressure limits are optional.
- **Outputs:** Use a specific gas ID. Outputs do not accept pressure limits.

## Gas amount and pressure {#pressure}

- `amount`: gas per recipe, in `GU`. Use a positive integer.
- Pressure values are non-negative integers in `Pa`. In-game, `1 atm` equals `100,000 Pa`.
- `.minimumPressure(Pa)`: minimum pressure that must remain after the draw.
- `.maximumPressure(Pa)`: highest supply pressure allowed before the draw.

## Examples {#examples}

```js
// 100 GU of natural air as an input or output
const air = CCBGas.of('createcraftedbeginning:natural_air', 100)

// 100 GU of a gas in the energized tag
const energizedAir = CCBGas.of('#createcraftedbeginning:energized', 100)

// After drawing 100 GU of natural air, the supply pressure must still be at least 1,000,000 Pa
const pressurizedAir = air.minimumPressure(1000000)

// Supply pressure must be at most 2,000,000 Pa before drawing 100 GU and at least 1,000,000 Pa afterward
const pressurizedEnergizedAir = energizedAir.minimumPressure(1000000).maximumPressure(2000000)
```

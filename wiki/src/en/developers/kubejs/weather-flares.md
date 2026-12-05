---
title: Weather Flares
description: "Weather flare KubeJS settings: choose flare types, allowed positions and weather operations by dimension."
editLink: false
---

# Weather Flares {#weather-flares}

**Syntax:** `event.add(dimension, settings)` in `CCBEvents.weatherFlareHandler(...)`.

::: info Usage
Weather flares fired into the air by the [Airtight Cannon](./airtight-cannon.md) change the weather. Choose which flares a dimension accepts, or connect them to that dimension's own weather system.
:::

**Features:**

- Use a full dimension ID for `dimension`, such as `minecraft:overworld`.
- The Overworld supports all four weather flares by default. Registering settings for it allows only the types listed in `effects`.
- The Overworld can use [vanilla weather operations](#overworld-settings). Other dimensions need a [custom weather operation](#custom-weather).

## Flare Types {#flare-effects}

| Flare | Value in `effects` | Vanilla Overworld Effect |
| --- | --- | --- |
| Sunny Flare | `CLEAR` | Switch to clear weather |
| Rain Flare | `RAIN` | Start rain and stop thunder |
| Thunderstorm Flare | `THUNDER` | Start a thunderstorm |
| Anchor Flare | `TOGGLE_CYCLE` | Toggle the weather cycle |

## Simple Overworld Settings {#overworld-settings}

- `effects` is required. Add `canApply` to restrict firing and trigger positions.
- To keep vanilla Overworld weather operations, omit `capture`, `apply` and `restore`.

| Parameter | Effect | Accepted values |
| --- | --- | --- |
| `effects` | Selects the allowed flare types | An array of one to four distinct names from the [flare types table](#flare-effects) |
| `canApply(level, pos, effect)` | Checks the muzzle position when firing and the trigger position just before applying the effect | Return `true` to allow the action or `false` to block it. Omit the callback to allow all positions. |

## Custom Weather {#custom-weather}

- `effects` is required and `canApply` is optional. Both accept the same values as in [Simple Overworld Settings](#overworld-settings).
- To replace vanilla Overworld weather operations or use another dimension’s weather system, supply `capture`, `apply` and `restore` together.

| Callback | Effect | Return value |
| --- | --- | --- |
| `capture(context)` | Saves the state the operation will change, before the weather changes | The snapshot (`snapshot`) passed to `apply` and `restore` |
| `apply(context, snapshot)` | Changes the weather after the snapshot is captured | An [operation result](#weather-result) object with the required boolean field `applied`, for example `{ applied: true }` |
| `restore(context, snapshot)` | Restores the saved state if `apply` throws, returns an invalid result, or sets `applied` to `false` | No return value required |

### Operation Result {#weather-result}

Return an object from `apply`. For a successful operation, `{ applied: true }` is enough. Include the relevant storm flags for advancement checks.

| Field | Meaning | Accepted values |
| --- | --- | --- |
| `applied` | Whether the weather operation took effect | Required: `true` or `false` |
| `clearedStorm` | Whether the operation changed rain or a thunderstorm to clear weather | `true` or `false`; defaults to `false` |
| `anchoredStorm` | Whether there is a thunderstorm and the weather cycle is off after the operation | `true` or `false`; defaults to `false` |

### Callback Context {#weather-context}

- **Trigger location and effect:** `context.level()` returns the world, `context.pos()` the trigger position, and `context.effect().name()` the effect name.
- **Flare:** `context.flareStack()` returns an `ItemStack` copy of one fired flare.
- **Default duration:** `context.durationTicks()` returns the duration in ticks based on how far the flare rose. Sunny, Rain and Thunderstorm Flares have a default duration of 24,000 ticks after rising 32 blocks.

## Examples {#recipe}

### Allow Sunny and Rain {#allow-flare-types}

```js
CCBEvents.weatherFlareHandler(event => {
    // The Overworld allows only Sunny and Rain Flares. Both keep their vanilla effects.
    event.add('minecraft:overworld', {
        effects: ['CLEAR', 'RAIN']
    })
})
```

### Limit Flare Locations {#limit-flare-positions}

```js
CCBEvents.weatherFlareHandler(event => {
    // For Sunny and Rain Flares, both the muzzle and trigger point must satisfy 0 ≤ X < 128 and 0 ≤ Z < 128.
    event.add('minecraft:overworld', {
        effects: ['CLEAR', 'RAIN'],
        canApply: (level, pos) => {
            const x = pos.x()
            const z = pos.z()
            return x >= 0 && x < 128 && z >= 0 && z < 128
        }
    })
})
```

### Set the Rain Timer {#custom-rain}

```js
CCBEvents.weatherFlareHandler(event => {
    // The Overworld allows only Rain Flares. On activation, set the rain timer to 12,000 ticks and enable the weather cycle.
    event.add('minecraft:overworld', {
        effects: ['RAIN'],
        capture: context => {
            const data = context.level().getLevelData()
            return {
                clearTime: data.getClearWeatherTime(),
                rainTime: data.getRainTime(),
                thunderTime: data.getThunderTime(),
                raining: data.isRaining(),
                thundering: data.isThundering()
            }
        },
        apply: (context, snapshot) => {
            context.level().setWeatherParameters(0, 12000, true, false)
            return { applied: true }
        },
        restore: (context, snapshot) => {
            const data = context.level().getLevelData()
            data.setClearWeatherTime(snapshot.clearTime)
            data.setRainTime(snapshot.rainTime)
            data.setThunderTime(snapshot.thunderTime)
            data.setRaining(snapshot.raining)
            data.setThundering(snapshot.thundering)
        }
    })
})
```

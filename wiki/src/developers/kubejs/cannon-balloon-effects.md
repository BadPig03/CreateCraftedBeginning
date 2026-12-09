---
title: 加农炮气球效果
description: 按气球所在位置的环境压力设置飞行尾迹和破裂效果。
editLink: false
---

# 加农炮气球效果 {#cannon-balloon-effects}

**语法：** `CCBEvents.airtightCannonHandler(...)`中调用`event.addPressureEffects(gas, profileId, effects)`

::: info 用途
让同一种气体的气球在不同环境压力下使用不同的尾迹或破裂效果。
:::

## 参数 {#balloon-settings}

- `explode`或`afterExplode`不允许同时填写。

| 参数          | 作用        | 取值                                                                                                         |
|-------------|-----------|------------------------------------------------------------------------------------------------------------|
| `gas`       | 气球使用的气体   | 已注册的具体气体ID                                                                                                 |
| `profileId` | 指定生效的压力档位 | [非普通档的档位ID](./pressure-profiles.md#built-in-profiles)；普通档用[气密加农炮的 `add`](./airtight-cannon.md#callbacks)设置 |
| `effects`   | 设置尾迹和破裂效果 | 可填写`particles`、`explode`或`afterExplode`                                                                    |

## 选档与回调 {#balloon-effects}

- 气球按所在位置的环境压力[选档与回退](./pressure-profiles.md#profile-selection)。
- 混装气球只使用气量最多的组分选择尾迹和破裂效果；气量并列时取球中靠前的组分。破裂倍率只计算该组分的气量。
- 气球破裂时，`context.sourcePressurePa()`固定返回100000Pa。

## 示例 {#balloon-example}

假设已注册`tutorial:violet_air`（紫辉空气）。

```js
CCBEvents.airtightCannonHandler(event => {
    const particleTypes = Java.loadClass('net.minecraft.core.particles.ParticleTypes')
    const highPressure = 'createcraftedbeginning:high_pressure'

    // 紫辉空气气球进入高压档后留下末地烛粒子，破裂时仍触发默认爆发。
    event.addPressureEffects('tutorial:violet_air', highPressure, {
        particles: (level, pos, velocity) => {
            level.addParticle(
                particleTypes.END_ROD, pos.x(), pos.y(), pos.z(), 0, 0, 0
            )
        }
    })
})
```

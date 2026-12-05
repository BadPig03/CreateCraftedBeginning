---
title: 气体释放效果
description: 气体释放KubeJS配置：按气体和压力档位设置排气效果、触发气量和冷却。
editLink: false
---

# 气体释放效果 {#gas-release}

**语法：** `CCBEvents.gasReleaseHandler(...)`中调用`event.add(gas, settings)`

::: info 用途
气体排入环境时，可以为范围内的生物灭火或施加状态效果。
:::

**功能：**

- `gas`使用已注册的具体气体ID。
- 同一种气体在每个[压力档位](./pressure-profiles.md)只能注册一套[参数](#release-settings)。排气时按来源压力[选档与回退](./pressure-profiles.md#profile-selection)。
- 达到[触发条件](#effect-trigger)时执行回调。未匹配到效果时，气体照常排出。

## 参数 {#release-settings}

- `settings`必须填写[回调](#callbacks)`apply(context)`，其余参数可省略。

| 参数                  | 作用                 | 取值                                                 | 默认值    |
|---------------------|--------------------|----------------------------------------------------|--------|
| `profileId`         | 指定效果生效的压力档位        | [压力档位ID](./pressure-profiles.md#built-in-profiles) | 普通档    |
| `amountPerEffectGU` | 每次触发效果所需的气量        | $[1, 9007199254740991]$内的整数，单位为GU                  | 1000GU |
| `cooldownTicks`     | 同一处连续排气两次触发之间的最短间隔 | $[1, 2147483647]$内的整数，单位为tick                      | 1tick  |
| `showOutline`       | 是否允许显示效果范围轮廓       | `true`或`false`                                     | `true` |

## 触发条件 {#effect-trigger}

- 连续排气时，气体种类、气体组件或来源压力档位变化都会使气量重新累计。
- 冷却期间跳过的效果不会补发。

| 排气方式                                      | 何时执行`apply`                              | 冷却                              |
|-------------------------------------------|------------------------------------------|---------------------------------|
| 一次性排气（如气罐手动排气）                            | 单次排出的气量达到`amountPerEffectGU`时执行一次        | 不受冷却限制                          |
| 连续排气（如[气密稳压泵排气](#regulator-pump-exhaust)） | 同一排气点的累计气量达到`amountPerEffectGU`且冷却已结束时执行 | 至少间隔`cooldownTicks`，每tick最多执行一次 |

## 气密稳压泵排气 {#regulator-pump-exhaust}

- 两种排气的[释放原因](#release-causes)都是`ATMOSPHERIC_OUTLET`，但分别累计气量、计算冷却。

| 排气方式 | 何时排气        | 效果范围  | `context.mode().name()` |
|------|-------------|-------|-------------------------|
| 正向排气 | 泵将气体送至开放管口  | 沿管口朝向 | `DIRECTIONAL`           |
| 超压泄放 | 出口侧压力超过泄放下限 | 泵周围   | `RADIAL`                |

## 回调 {#callbacks}

- 在`apply(context)`中，用`context.findEntities(type)`查询效果范围内指定类型的实体。
- 需要筛选时，使用`context.findEntities(type, predicate)`。
- 查询范围随`Sable`物理结构移动和旋转。

| 方法                                | 返回值                             |
|-----------------------------------|---------------------------------|
| `context.level()`                 | 排气所在的世界                         |
| `context.gas()`                   | 本次排出的气体堆的副本                     |
| `context.gasAmount()`             | 本次排出的气量，单位为GU，不含之前累计的气量         |
| `context.sourcePos()`             | 排气来源的位置                         |
| `context.effectPos()`             | 效果生效的位置                         |
| `context.direction()`             | 排气方向；无方向时为空                     |
| `context.sourcePressurePa()`      | 来源压力，单位为Pa；未知时为空                |
| `context.atmosphericPressurePa()` | 效果位置的环境压力，单位为Pa                 |
| `context.pressureDeltaPa()`       | 来源压力减去环境压力，单位为Pa，最低为0；来源压力未知时为空 |

### 释放原因 {#release-causes}

用`context.cause().name()`区分以下释放原因：

| 取值                   | 释放原因      |
|----------------------|-----------|
| `ATMOSPHERIC_OUTLET` | 向大气排气     |
| `MANUAL_VENT`        | 手动排气      |
| `TANK_REMOVAL`       | 拆除储气部件    |
| `OVERFLOW`           | 气体超出储存容量  |
| `RUPTURE`            | 储气部件或管道破裂 |

## 示例 {#recipe}

以下示例为已注册的紫辉空气（`tutorial:violet_air`）设置灭火效果。

```js
CCBEvents.gasReleaseHandler(event => {
    const livingEntity = Java.loadClass(
        'net.minecraft.world.entity.LivingEntity'
    )
    const extinguish = context => {
        if (context.level().isClientSide()) {
            return
        }

        context.findEntities(livingEntity).forEach(entity => {
            entity.clearFire()
        })
    }

    // 普通档：使用默认触发气量和冷却。
    event.add('tutorial:violet_air', { apply: extinguish })

    // 高压档：触发气量为250GU，连续排气的冷却为20tick。
    event.add('tutorial:violet_air', {
        profileId: 'createcraftedbeginning:high_pressure',
        amountPerEffectGU: 250,
        cooldownTicks: 20,
        apply: extinguish
    })
})
```

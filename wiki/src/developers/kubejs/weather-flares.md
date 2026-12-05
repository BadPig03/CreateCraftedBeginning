---
title: 天气弹
description: 天气弹KubeJS配置：按维度设置可用弹种、使用位置和天气操作。
editLink: false
---

# 天气弹 {#weather-flares}

**语法：** `CCBEvents.weatherFlareHandler(...)`中调用`event.add(dimension, settings)`

::: info 用途
[气密加农炮](./airtight-cannon.md)将天气弹打到空中后改变天气。可以按维度选择允许使用的弹种，也可以接入该维度自己的天气系统。
:::

**功能：**

- `dimension`填写完整的维度ID，例如`minecraft:overworld`。
- 主世界在未注册设置时支持四种天气弹。注册后只允许`effects`中列出的弹种。
- 主世界可以[沿用原版天气操作](#overworld-settings)。其他维度需要注册[自定义天气操作](#custom-weather)。

## 弹种 {#flare-effects}

| 天气弹 | `effects`取值    | 主世界原版效果    |
|-----|----------------|------------|
| 晴天弹 | `CLEAR`        | 切换为晴天      |
| 降雨弹 | `RAIN`         | 切换为降雨，关闭雷暴 |
| 雷暴弹 | `THUNDER`      | 切换为雷暴      |
| 锚定弹 | `TOGGLE_CYCLE` | 切换天气更替的开关  |

## 主世界简单配置 {#overworld-settings}

- `effects`必填。需要限制发射和触发位置时，再填写`canApply`。
- 沿用主世界的原版天气操作时，省略`capture`、`apply`和`restore`。

| 参数                             | 作用                   | 取值                                         |
|--------------------------------|----------------------|--------------------------------------------|
| `effects`                      | 指定允许使用的弹种            | 从[弹种表](#flare-effects)中选取1~4个不重复的效果名称，组成数组 |
| `canApply(level, pos, effect)` | 发射时检查炮口位置，生效前再检查触发位置 | 返回`true`表示允许，`false`表示禁止；省略时不限制位置          |

## 自定义天气 {#custom-weather}

- `effects`必填，`canApply`可选，两者的取值与[主世界简单配置](#overworld-settings)相同。
- 要替换主世界的原版天气操作，或接入其他维度的天气系统，必须同时填写`capture`、`apply`和`restore`。

| 回调                           | 作用                                          | 返回值                                                             |
|------------------------------|---------------------------------------------|-----------------------------------------------------------------|
| `capture(context)`           | 改变天气前，保存本次操作会改动的状态                          | 快照`snapshot`，供`apply`和`restore`使用                               |
| `apply(context, snapshot)`   | 取得快照后执行天气操作                                 | [操作结果](#weather-result)对象，必含布尔字段`applied`，例如`{ applied: true }` |
| `restore(context, snapshot)` | `apply`报错、返回无效结果或`applied`为`false`时，按快照恢复天气 | 无需返回值                                                           |

### 操作结果 {#weather-result}

`apply`返回一个对象。操作成功时，返回`{ applied: true }`即可；需要判定进度时，再填写对应的风暴标记。

| 字段              | 作用                  | 取值                        |
|-----------------|---------------------|---------------------------|
| `applied`       | 本次天气操作是否生效          | 必填，`true`或`false`         |
| `clearedStorm`  | 本次操作是否将雨或雷暴切换为晴天    | `true`或`false`，默认为`false` |
| `anchoredStorm` | 操作后是否处于雷暴状态且天气更替已关闭 | `true`或`false`，默认为`false` |

### 回调可读取的信息 {#weather-context}

- **触发位置与效果：** `context.level()`返回世界，`context.pos()`返回触发位置，`context.effect().name()`返回效果名称。
- **天气弹：** `context.flareStack()`返回本次发射的一枚天气弹的`ItemStack`副本。
- **默认时长：** `context.durationTicks()`返回按上升高度计算的时长，单位为tick。晴天弹、降雨弹和雷暴弹上升32格时，默认时长为24000tick。

## 示例 {#recipe}

### 只允许晴天弹和降雨弹 {#allow-flare-types}

```js
CCBEvents.weatherFlareHandler(event => {
    // 主世界只允许晴天弹和降雨弹，两者仍使用原版效果。
    event.add('minecraft:overworld', {
        effects: ['CLEAR', 'RAIN']
    })
})
```

### 限制使用位置 {#limit-flare-positions}

```js
CCBEvents.weatherFlareHandler(event => {
    // 晴天弹和降雨弹的炮口与触发点都必须满足0≤X<128、0≤Z<128。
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

### 设置降雨计时 {#custom-rain}

```js
CCBEvents.weatherFlareHandler(event => {
    // 主世界只允许降雨弹。触发后将降雨计时设为12000tick，开启天气更替。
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

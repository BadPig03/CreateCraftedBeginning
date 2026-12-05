---
title: 大气抽气与环境压力
description: 大气KubeJS配置：按位置设置开放管口能抽到的气体和当地环境压力。
editLink: false
---

# 大气抽气与环境压力 {#atmosphere-provider}

**语法：** `CCBEvents.atmosphereProvider(...)`中调用`event.add(id, settings)`

::: info 用途
按维度、坐标或方块设置开放管口能抽到的气体，也可以改变当地的环境压力。
:::

**功能：**

- `id`使用唯一的规则ID，例如`tutorial:high_altitude`。
- 一条规则可同时设置[大气成分和环境压力](#atmosphere-settings)，也可以只设置一项。
- 大气成分决定抽到哪种气体，环境压力参与进气和排气。

## 参数 {#atmosphere-settings}

- `add`至少填写`composition`和`pressurePa`中的一项。
- 多条规则可分别提供气体和压力，见[查询规则](#atmosphere-rules)。

| 参数                        | 作用                          | 取值                                                           |
|---------------------------|-----------------------------|--------------------------------------------------------------|
| `priority`                | 设置规则优先级                     | $[-2147483648, 2147483647]$内的整数，默认为0                         |
| `composition(level, pos)` | 决定该位置可抽取的气体                 | 回调返回已注册的具体气体ID或`null`。返回`createcraftedbeginning:empty`表示无气可抽 |
| `pressurePa(level, pos)`  | 设置该位置的环境压力。实际压力最高为2400000Pa | 回调返回$[0, 9007199254740991]$内的整数或`null`。返回0表示零气压              |

## 查询规则 {#atmosphere-rules}

- 查询顺序：先查`priority`较高的规则。优先级相同时，按完整规则ID的字典序从小到大查询。
- 结果选择：气体和压力各取第一个有效结果。某条规则未填写对应回调或回调返回`null`时，只继续查找该项；没有匹配结果时沿用内置规则。
- 固定管口的两个回调都以管口外侧相邻的一格为`pos`；管口位于移动结构上时，按下表确定`pos`。

| 回调            | 移动结构上的查询位置                                    |
|---------------|-----------------------------------------------|
| `composition` | 管口找到的实际来源方块（如气泡柱）。<br/>没有找到非空气方块时，使用管口外侧的世界坐标 |
| `pressurePa`  | 始终使用管口外侧的世界坐标                                 |

## 示例 {#recipe}

假设已注册`tutorial:thin_air`（稀薄空气）。

```js
CCBEvents.atmosphereProvider(event => {
    const isHighAltitude = (level, pos) => {
        const dimension = level.getDimension().toString()
        return dimension === 'minecraft:overworld' && pos.getY() >= 160
    }

    // 主世界Y≥160时，环境压力设为60000Pa，空气方块提供稀薄空气，非空气方块只改压力。其他位置沿用原有规则。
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

---
title: 温控器
description: 温控器KubeJS配置：按方块ID、状态属性或标签设置单格温控值。
editLink: false
---

# 温控器 {#thermoregulator}

**语法：** `CCBEvents.airtightThermoregulatorHandler(...)`中调用`event.add(selector, temperature)`

::: info 用途
气密反应釜和气密分离塔累加底面下方3×3区域的温控值，再匹配配方的温度条件。
:::

**功能：**

- 为匹配的方块设置单格温控值。未匹配脚本规则的方块沿用原有的加热或制冷效果。

## 参数 {#thermoregulator-settings}

- `add`必须同时填写`selector`和`temperature`。
- `temperature`回调在采样时接收世界`level`、方块位置`pos`和当前方块状态`state`，返回有限数值或温度名。

| 参数            | 作用        | 取值                                 |
|---------------|-----------|------------------------------------|
| `selector`    | 选择规则适用的方块 | [方块ID、带状态属性的方块ID或方块标签](#selectors) |
| `temperature` | 设置单格温控值   | 有限数值（允许小数）、[温度名](#temperature)或回调  |

### 方块筛选 {#selectors}

- 状态筛选只检查`[...]`中列出的属性。
- 匹配优先级从高到低：带状态属性的方块ID→普通方块ID→方块标签。
- 同一选择器不能重复注册。多个不同的同类选择器匹配同一方块状态时，使用最后注册的一条。

| 写法                            | 匹配范围                      |
|-------------------------------|---------------------------|
| `minecraft:furnace`           | 所有熔炉                      |
| `minecraft:furnace[lit=true]` | 已点燃的熔炉，朝向不限               |
| `#minecraft:planks`           | 带有`minecraft:planks`标签的方块 |

### 温控值 {#temperature}

- 正数加热，负数制冷，正负值可以相抵。
- 温控值为0时，该方块既不加热也不制冷。

| 温度名            | 单格温控值 |
|----------------|------:|
| `superchilled` |    -3 |
| `chilled`      |    -1 |
| `none`         |     0 |
| `heated`       |    +1 |
| `superheated`  |    +3 |

## 示例 {#recipe}

```js
CCBEvents.airtightThermoregulatorHandler(event => {
    // 点燃的熔炉每格+1。
    event.add('minecraft:furnace[lit=true]', 'heated')
    
    // 浮冰每格-0.5。
    event.add('minecraft:packed_ice', -0.5)
    
    // 紫水晶块收到红石信号时+3，否则为0。
    event.add('minecraft:amethyst_block', (level, pos, state) => {
        return level.hasNeighborSignal(pos) ? 'superheated' : 'none'
    })
})
```

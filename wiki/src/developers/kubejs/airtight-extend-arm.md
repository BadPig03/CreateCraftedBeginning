---
title: 气密伸缩臂
description: 气密伸缩臂KubeJS配置：按气体设置耗气倍率、交互范围和攻击击退加成。
editLink: false
---

# 气密伸缩臂 {#airtight-extend-arm}

**语法：** `CCBEvents.airtightArmHandler(...)`中调用`event.add(gas, settings)`或`event.modify(gas, changes)`

::: info 用途
手持气密伸缩臂可扩大方块和实体交互范围，并增强攻击击退。
:::

**功能：**

- `gas`使用已注册的具体气体ID。
- 每种气体只允许用`add`注册一套[参数](#arm-settings)，已有参数用`modify`调整。
- 气密伸缩臂只消耗允许装备使用的气体。

## 参数 {#arm-settings}

- 四项参数均必须为非负数，允许小数。
- `add`必须填齐四项参数。
- `modify`至少填写一项参数，未填写的参数会保留原值。

| 参数                      | 作用         | 气体未注册伸缩臂参数时的取值 |
|-------------------------|------------|----------------|
| `consumptionMultiplier` | 基础耗气量的倍率   | 1              |
| `blockRangeBonus`       | 方块交互距离的增加量 | 2格             |
| `entityRangeBonus`      | 实体交互距离的增加量 | 2格             |
| `knockbackBonus`        | 攻击击退属性的增加量 | 0.5            |

## 示例 {#recipe}

```js
CCBEvents.airtightArmHandler(event => {
    // 将蒸汽的方块交互距离加成从8格降至4格，实体交互距离加成仍为8格。
    event.modify('createcraftedbeginning:steam', {
        blockRangeBonus: 4
    })
})
```

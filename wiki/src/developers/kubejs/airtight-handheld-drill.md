---
title: 气密手持钻
description: 气密手持钻KubeJS配置：按气体设置伤害加成、耗气倍率、命中效果和附加提示。
editLink: false
---

# 气密手持钻 {#airtight-handheld-drill}

**语法：** `CCBEvents.airtightDrillHandler(...)`中调用`event.add(gas, settings)`或`event.modify(gas, changes)`

::: info 用途
气密手持钻使用气罐中的气体挖掘方块和攻击实体。
:::

**功能：**

- `gas`使用已注册的具体气体ID。
- 每种气体只允许用`add`注册一套[参数](#drill-settings)，已有参数用`modify`调整。
- 气密手持钻只消耗允许装备使用的气体。

要查询或更换安装升级所需的物品，见[升级材料](./upgrade-materials.md)。

## 参数 {#drill-settings}

- `add`必须填齐两项数值参数，[回调](#callbacks)可省略。
- `modify`至少填写一项数值参数。未填写的参数保留原值，原有回调不变。

| 参数                      | 作用            | 取值                    | 气体未注册手持钻参数时的取值 |
|-------------------------|---------------|-----------------------|----------------|
| `damageBonus`           | 在1点基础伤害上增加的伤害 | $[0, 2147483646]$内的整数 | 0              |
| `consumptionMultiplier` | 调整挖掘和攻击的基础耗气量 | 非负数，允许小数              | 1              |

## 回调 {#callbacks}

- `onHit(target, player, level)`在服务端对实体造成伤害且完成该次耗气结算后执行。默认暴击粒子照常显示。
- `appendTooltip(drill, context, tooltip, flag)`为当前显示的气体追加物品说明。用`tooltip.add(...)`添加文本，显示在标准耗气和伤害提示之后。

## 示例 {#recipe}

假设已注册`tutorial:violet_air`（紫辉空气）。

```js
CCBEvents.airtightDrillHandler(event => {
    // 紫辉空气增加3点伤害，耗气为基础值的75%，命中后点燃目标4秒。
    event.add('tutorial:violet_air', {
        damageBonus: 3,
        consumptionMultiplier: 0.75,
        onHit: (target, player, level) => {
            target.igniteForSeconds(4)
        }
    })

    // 只将炽热空气的耗气倍率改为0.6，保留原有伤害和点燃效果。
    event.modify('createcraftedbeginning:ultrawarm_air', {
        consumptionMultiplier: 0.6
    })
})
```

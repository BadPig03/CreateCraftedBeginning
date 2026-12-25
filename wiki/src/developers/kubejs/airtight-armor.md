---
title: 气密盔甲
description: 气密盔甲KubeJS配置：按气体设置各部位的耗气倍率、鞘翅助推和负面效果防护。
editLink: false
---

# 气密盔甲 {#airtight-armor}

**语法：** `CCBEvents.airtightArmorsHandler(...)`中调用`event.add(gas, settings)`或`event.modify(gas, changes)`

::: info 用途
启用对应升级且有气罐供气时，气密盔甲的头盔可拦截状态效果，胸甲可在滑翔时助推。
:::

**功能：**

- `gas`使用已注册的具体气体ID。
- 每种气体只允许用`add`注册一套[参数](#armor-settings)，已有参数用`modify`调整。
- 气密盔甲只消耗允许装备使用的气体。

要查询或更换安装升级所需的物品，见[升级材料](./upgrade-materials.md)。

## 参数 {#armor-settings}

- `add`必须填齐四个部位的耗气倍率、火箭飞行时间和防护回调。
- `modify`只填要修改的字段，其余沿用当前值。

| 参数                     | 作用                                                                          | 气体未注册盔甲参数时的取值  |
|------------------------|-----------------------------------------------------------------------------|----------------|
| `consumption`          | 头盔（`helmet`）、胸甲（`chestplate`）、护腿（`leggings`）、靴子（`boots`）的耗气倍率。须为非负有限数，允许小数。 | 各部位均为1         |
| `elytraRocketDuration` | 原版火箭的飞行时间档位，取0–255的整数。0表示该气体不能主动助推，但仍可供普通滑翔使用。                              | 1              |
| `canCureEffect`        | 接收即将施加的`MobEffectInstance`。返回`true`时，已启用负面效果防护升级且供气充足的头盔可拦截该效果。             | 仅拦截可用牛奶解除的有害效果 |

## 示例 {#recipe}

```js
CCBEvents.airtightArmorsHandler(event => {
    // 把蒸汽的火箭飞行时间改为2，其余不变。
    event.modify('createcraftedbeginning:steam', {
        elytraRocketDuration: 2
    })
})
```

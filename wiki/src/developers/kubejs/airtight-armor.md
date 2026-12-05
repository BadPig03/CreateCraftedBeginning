---
title: 气密盔甲
description: 气密盔甲KubeJS配置：按气体设置各部位的耗气倍率、鞘翅助推和效果防护。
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

- 四个部位的耗气倍率和鞘翅助推倍率均须为有限非负数，允许小数。
- `add`必须填齐四个部位的耗气倍率、助推倍率和防护回调。
- `modify`至少填写一个倍率或防护回调，未填写的参数保留原值。

| 参数                      | 作用                                                                  | 气体未注册盔甲参数时的取值  |
|-------------------------|---------------------------------------------------------------------|----------------|
| `consumption`           | 分别设置头盔（`helmet`）、胸甲（`chestplate`）、护腿（`leggings`）和靴子（`boots`）的基础耗气倍率 | 1              |
| `elytraBoostMultiplier` | 每次助推增加的速度倍率                                                         | 0.5            |
| `canCureEffect`         | 接收即将施加的`MobEffectInstance`。返回`true`时，已启用效果防护升级且供气充足的头盔可拦截该效果        | 仅拦截可用牛奶清除的有害效果 |

## 示例 {#recipe}

假设已注册`tutorial:violet_air`（紫辉空气）。

```js
CCBEvents.airtightArmorsHandler(event => {
    // 紫辉空气：头盔和靴子分别按基础耗气的80%和90%计算。
    // 鞘翅助推倍率为1.2，头盔支持防护非有益效果。
    event.add('tutorial:violet_air', {
        consumption: {
            helmet: 0.8,
            chestplate: 1,
            leggings: 1,
            boots: 0.9
        },
        elytraBoostMultiplier: 1.2,
        canCureEffect: effect => !effect.getEffect().value().isBeneficial()
    })

    // 仅将自然空气的头盔耗气倍率改为0.8。
    event.modify('createcraftedbeginning:natural_air', {
        consumption: { helmet: 0.8 }
    })
})
```

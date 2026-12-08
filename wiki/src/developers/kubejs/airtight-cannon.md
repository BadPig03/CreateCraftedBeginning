---
title: 气密加农炮
description: 气密加农炮KubeJS配置：按气体设置风弹的伤害、耗气、外观和效果。
editLink: false
---

# 气密加农炮 {#airtight-cannon}

**语法：** `CCBEvents.airtightCannonHandler(...)`中调用`event.add(gas, settings)`或`event.modify(gas, changes)`

::: info 用途
气密加农炮使用气罐中的气体发射风弹。
:::

**功能：**

- `gas`使用已注册的具体气体ID。
- 每种气体只允许用`add`注册一套[参数](#cannon-settings)，已有参数用`modify`调整。
- 气密加农炮按气罐供给顺序使用任意气体。
- <span id="balloon-effects"></span><span id="balloon-example"></span>普通档气球沿用`add`设置的尾迹和爆发效果。要根据环境压力改变这些效果，见[加农炮气球效果](./cannon-balloon-effects.md)。

要按维度设置可用弹种和天气效果，见[天气弹](./weather-flares.md)。

## 参数 {#cannon-settings}

- `add`可省略任一参数或[回调](#callbacks)。
- `modify`只能填写`consumptionMultiplier`，其余参数和回调保留原值。

| 参数                      | 作用          | 取值                                                                                 | 默认值                                                     |
|-------------------------|-------------|------------------------------------------------------------------------------------|---------------------------------------------------------|
| `directHitDamage`       | 风弹直击伤害      | 非负数，允许小数                                                                           | 1点                                                      |
| `consumptionMultiplier` | 基础耗气倍率      | 非负数，允许小数                                                                           | 1                                                       |
| `modelType`             | 风弹模型        | `CORE_ONLY`：只显示核心；<br/>`WITH_WIND`：增加水平风环；<br/>`WITH_WIND_ROTATED`：内外风环各向相反方向倾斜45° | `CORE_ONLY`                                             |
| `animationType`         | 风弹动画        | `ONLY_CORE`：只旋转核心；<br/>`WITH_WIND_Y`、`WITH_WIND_Z`：风环也分别绕Y轴、Z轴旋转                   | `ONLY_CORE`                                             |
| `rotationMultiplier`    | 旋转速度，符号代表方向 | 允许小数                                                                               | 1                                                       |
| `texture`               | 风弹贴图        | 包含`textures/`路径和`.png`扩展名的资源ID                                                     | `minecraft:textures/entity/projectiles/wind_charge.png` |

## 回调 {#callbacks}

- `icon(level)`返回物品ID，用作加农炮上的气体图标。省略时显示原版风弹图标，返回未注册的物品ID时显示屏障图标。
- `particles(level, pos, velocity)`在客户端绘制飞行尾迹。省略时不生成尾迹粒子。
- `explode(level, pos, context)`替换默认爆发。`context.projectile()`返回爆发的来源实体（风弹或气球），`context.effectMultiplier()`返回效果倍率。
- `afterExplode(level, pos, context)`在服务端默认爆发完成后追加效果。
- `explode`和`afterExplode`最多填写一项。两项都省略时，使用默认爆发。
- `text(cannon, context, tooltip, flag)`为当前气体追加物品提示。用`tooltip.add(...)`添加文本。


## 示例 {#recipe}

假设已注册`tutorial:violet_air`（紫辉空气）。

```js
CCBEvents.airtightCannonHandler(event => {
    // 紫辉空气：风弹直击伤害为4点，耗气按基础值的80%计算。
    event.add('tutorial:violet_air', {
        directHitDamage: 4,
        consumptionMultiplier: 0.8
    })

    // 只将炽热空气的发射耗气倍率改为0.6。
    event.modify('createcraftedbeginning:ultrawarm_air', {
        consumptionMultiplier: 0.6
    })
})
```

---
title: 特斯拉涡轮机
description: 特斯拉涡轮机KubeJS配置：按气体设置基础等级和最高等级。
editLink: false
---

# 特斯拉涡轮机 {#tesla-turbine}

**语法：** `CCBEvents.airtightTurbineHandler(...)`中调用`event.add(gas, baseLevel, maxLevel)`

::: info 用途
特斯拉涡轮机利用喷嘴喷出的气体驱动转子，输出动力。
:::

**功能：**

- `gas`使用已注册的具体气体ID。
- 每种气体只允许注册一套[参数](#turbine-settings)。
- 喷嘴只接收已配置参数的气体，并将其储存在气室中。气室压力高于环境压力时才能喷气。

## 参数 {#turbine-settings}

- `add`必须同时填写`baseLevel`和`maxLevel`。
- 压力在1atm与16atm之间时，等级上限在两个参数值之间线性变化。

| 参数          | 作用                 | 取值范围                            |
|-------------|--------------------|---------------------------------|
| `baseLevel` | 气室压力不高于1atm时的等级上限  | $(0, \mathtt{maxLevel}]$，允许小数   |
| `maxLevel`  | 气室压力不低于16atm时的等级上限 | $[\mathtt{baseLevel}, 16]$，允许小数 |

## 示例 {#recipe}

假设已注册`tutorial:violet_air`（紫辉空气）。

```js
CCBEvents.airtightTurbineHandler(event => {
    // 紫辉空气在1atm、8.5atm和16atm下的等级上限分别为8.5、10.25和12级。
    event.add('tutorial:violet_air', 8.5, 12)
})
```

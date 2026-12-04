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

## 参数 {#turbine-settings}

- `baseLevel`设置气室压力不高于1atm时的等级上限。
- `maxLevel`设置气室压力达到16atm及以上时的等级上限。两者之间按喷气前的气室压力线性变化。

## 示例 {#recipe}

将脚本放在`kubejs/startup_scripts/`中，修改后需重启。

假设已注册`tutorial:violet_air`（紫辉空气）。

```js
CCBEvents.airtightTurbineHandler(event => {
    // 紫辉空气在1atm、8.5atm和16atm下的等级上限分别为8.5、10.25和12级。
    event.add('tutorial:violet_air', 8.5, 12)
})
```

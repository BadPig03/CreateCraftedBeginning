---
title: 气密引擎
description: 气密引擎KubeJS燃料配置：按气体设置做功系数和等级上限。
editLink: false
---

# 气密引擎 {#airtight-engine}

**语法：** `CCBEvents.airtightEngineHandler(...)`中调用`event.add(gas, workFactor, maxLevel)`

::: info 用途
气密驱动组消耗储罐中的气体，由气密引擎输出动力。
:::

**功能：**

- `gas`使用已注册的具体气体ID。
- 每种气体只允许注册一套[参数](#fuel-settings)。
- 气密驱动组会拒绝消耗未配置参数的气体。

## 参数 {#fuel-settings}

- `workFactor`设置做功系数。维持同一等级时，系数越高，所需气量越少。传入值必须大于0且小于等于32，允许小数。
- `maxLevel`设置等级上限，传入值必须为1~8的整数。

## 示例 {#recipe}

将脚本放在`kubejs/startup_scripts/`中，修改后需重启。

假设已注册`tutorial:violet_air`（紫辉空气）。

```js
CCBEvents.airtightEngineHandler(event => {
    // 紫辉空气的做功系数为1.5，等级上限为6级。
    event.add('tutorial:violet_air', 1.5, 6)
})
```

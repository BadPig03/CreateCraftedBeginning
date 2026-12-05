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
- 每种气体只允许注册一套[参数](#fuel-settings)，不随供气压力变化。
- 气密驱动组只消耗已配置参数的气体。

## 参数 {#fuel-settings}

- `add`必须同时填写`workFactor`和`maxLevel`。

| 参数           | 作用                     | 取值范围           |
|--------------|------------------------|----------------|
| `workFactor` | 做功系数。维持同一等级时，系数越高，耗气越少 | $(0, 32]$，允许小数 |
| `maxLevel`   | 燃料等级上限                 | $[1, 8]$内的整数   |

## 示例 {#recipe}

假设已注册`tutorial:violet_air`（紫辉空气）。

```js
CCBEvents.airtightEngineHandler(event => {
    // 紫辉空气的做功系数为1.5，等级上限为6级。
    event.add('tutorial:violet_air', 1.5, 6)
})
```

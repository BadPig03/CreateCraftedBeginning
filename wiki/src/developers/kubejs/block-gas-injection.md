---
title: 方块注气
description: 气体交换室KubeJS配置：按气体种类替换方块或修改方块状态。
editLink: false
---

# 方块注气 {#block-injection}

**语法：** `CCBEvents.blockGasInjectionHandler(...)`中调用`event.add(selector, gas, result)`

::: info 用途
气体交换室向正下方第二格的方块注气，中间留1格空位。
:::

**功能：**

- 为匹配的方块设置[注气结果](#result)，可以替换方块或修改方块状态。
- 同一方块可按气体种类分别设置耗气量和注气结果。
- `gas`支持[气体标签和压力条件](./gas-inputs-and-outputs.md)。
- 方块注气无需配方，不在JEI中显示。

要设置物品或流体的注气、抽气配方，见[气体交换室](./gas-exchange-chamber.md)。

## 参数 {#block-injection-settings}

- `add`必须同时填写`selector`、`gas`和`result`。
- 注气前后的方块均不能是空气，也不能带有方块实体。
- 只匹配气体种类、气量和压力均满足要求的规则。

| 参数         | 作用           | 取值                                 |
|------------|--------------|------------------------------------|
| `selector` | 选择规则适用的方块    | [方块ID、带状态属性的方块ID或方块标签](#selectors) |
| `gas`      | 设置气体种类和每次耗气量 | `CCBGas.of(gas, amount)`，气量单位为GU   |
| `result`   | 设置注气结果       | 方块ID、带状态属性的方块ID或[回调](#result)      |

### 方块筛选 {#selectors}

- 状态筛选只检查`[...]`中列出的属性。
- 匹配优先级从高到低：带状态属性的方块ID→普通方块ID→模组注册的规则→方块标签。
- 同一选择器可以重复注册。多条同类规则同时匹配时，使用最后注册的一条。

| 写法                               | 匹配范围                      |
|----------------------------------|---------------------------|
| `minecraft:farmland`             | 所有耕地                      |
| `minecraft:farmland[moisture=0]` | 湿度为0的耕地                   |
| `#minecraft:planks`              | 带有`minecraft:planks`标签的方块 |

### 注气结果 {#result}

- 只填写方块ID时，使用默认状态。例如，`minecraft:farmland`的默认湿度为0。要将湿度设为7，填写`minecraft:farmland[moisture=7]`。
- `result`回调接收当前方块状态`state`，返回方块ID、带状态属性的方块ID或新的方块状态。
- 返回`null`或原状态时，气体交换室不启动，也不消耗气体或尝试其他规则。

| 方法                        | 作用               |
|---------------------------|------------------|
| `state.getId()`           | 获取方块ID           |
| `state.getValue(name)`    | 获取指定属性的值，返回字符串   |
| `state.with(name, value)` | 返回只修改了指定属性的新方块状态 |

## 示例 {#recipe}

```js
CCBEvents.blockGasInjectionHandler(event => {
    const moistAir = 'createcraftedbeginning:moist_air'

    // 1泥土+2000GU潮湿空气→1泥巴
    event.add(
        'minecraft:dirt',
        CCBGas.of(moistAir, 2000),
        'minecraft:mud'
    )

    // 1耕地+500GU潮湿空气→湿度+1(上限为7)
    event.add(
        'minecraft:farmland',
        CCBGas.of(moistAir, 500),
        state => {
            const moisture = Number(state.getValue('moisture'))
            return moisture >= 7 ? null : state.with('moisture', moisture + 1)
        }
    )
})
```

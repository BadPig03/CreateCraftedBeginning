---
title: 压力档位
description: 设备处理器使用的压力档位ID、起始压力与回退规则。
editLink: false
---

# 压力档位 {#pressure-profiles}

按压力档位为同一种气体设置不同效果。

设置配方的最低和最高压力见[气体原料与产物](./gas-inputs-and-outputs.md#pressure)。

## 内置档位 {#built-in-profiles}

| 档位 | 档位ID                                   | 起始压力  |
|----|----------------------------------------|-------|
| 普通 | `createcraftedbeginning:normal`        | 0atm  |
| 高压 | `createcraftedbeginning:high_pressure` | 10atm |

## 选档与回退 {#profile-selection}

- 按实际压力选档，取起始压力不高于当前压力的最高档位。
- 查找气体处理器时，先查当前档位。当前档位未配置时，沿用最近的已配置低档。

## 示例 {#examples}

- 只配置了普通档时，即便压力已经超过10atm，也使用普通档的设置。
- 只配置了高压档时，如果压力不足10atm，则不会选中高压档的设置。

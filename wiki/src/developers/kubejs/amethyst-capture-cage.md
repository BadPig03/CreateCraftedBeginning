---
title: 紫晶捕捉笼
description: 紫晶捕捉笼KubeJS配置：按实体类型调整捕捉名单，按生物个体设置捕捉条件。
editLink: false
---

# 紫晶捕捉笼 {#amethyst-capture-cage}

**语法：** `CCBEvents.amethystCaptureCage(...)`中调用`event.setRule(entityId, predicate)`

::: info 用途
用空笼右键可捕捉的生物，它就会立即入笼。
:::

**功能：**

- 用实体类型标签`createcraftedbeginning:amethyst_cage_capturable`增删[捕捉名单](#defaults)中的生物种类。
- 用`setRule`按个体设置条件。该类型改用脚本判断，不再检查标签名单或默认尺寸限制；宠物归属、拴绳和骑乘限制仍然生效。
- 这些规则只影响生物捕捉。物品可以在背包或已放置的笼子中存取；手持笼子不能收取地上的掉落物。释放内容时不检查捕捉规则。

## 参数 {#rules}

- 同一类型多次调用`setRule`时，以最后一次为准。

| 参数          | 取值                                 |
|-------------|------------------------------------|
| `entityId`  | 已注册的实体类型ID，例如`minecraft:slime`     |
| `predicate` | 接收目标生物的回调。返回`true`允许捕捉，返回`false`拒绝 |

## 默认捕捉名单 {#defaults}

- 其他玩家的宠物、被拴住的生物、骑乘者和载有乘客的生物均不能捕捉。

| 捕捉条件  | 生物                                                            |
|-------|---------------------------------------------------------------|
| 无额外条件 | 悦灵、犰狳、美西螈、蝙蝠、蜜蜂、猫、鸡、狐狸、青蛙、豹猫、鹦鹉、兔子、鳕鱼、河豚、鲑鱼、蝌蚪、热带鱼、末影螨、蠹虫、潜影贝 |
| 仅限小型  | 史莱姆、岩浆怪                                                       |

## 示例 {#recipe}

```js
ServerEvents.tags('entity_type', event => {
    // 将洞穴蜘蛛加入捕捉名单
    event.add('createcraftedbeginning:amethyst_cage_capturable', 'minecraft:cave_spider')
})

CCBEvents.amethystCaptureCage(event => {
    // 允许捕捉小型和中型史莱姆
    event.setRule('minecraft:slime', slime => {
        const size = slime.getSize()
        return size === 1 || size === 2
    })
})
```

---
title: 气体标签
description: 将自定义气体和已有气体加入同一标签，在配方中按标签选取气体原料。
editLink: false
---

# 气体标签 {#gas-tags}

::: info 用途
让同一份配方接受多种空气。
:::

## 注册时添加标签 {#tag-on-registration}

- 添加标签时，标签ID不带`#`。
- 要为同一种气体添加多个标签，可向`.tag(...)`传入标签ID数组。

## 给已有气体添加标签 {#gas-tag-example}

```js
ServerEvents.tags('createcraftedbeginning:gas', event => {
    event.add('tutorial:industrial_air', 'createcraftedbeginning:natural_air')
    event.add('tutorial:industrial_air', 'createcraftedbeginning:ultrawarm_air')
})
```

## 在配方中引用标签 {#recipe-input}

- 将标签用作[配方气体原料](./gas-inputs-and-outputs.md)时，在标签ID前加`#`。
```js
// 接受50GU炽热空气或50GU自然空气
CCBGas.of('#tutorial:industrial_air', 50)
```

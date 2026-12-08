---
title: 气体注册
description: 用KubeJS注册气体，设置名称、图标和装备供气资格。
editLink: false
---

# 气体注册 {#gas-registration}

**语法：** 在`StartupEvents.registry('createcraftedbeginning:gas', ...)`中调用`event.create(gasId)`

::: info 用途
注册自定义气体。
:::

**功能：**

- 每种气体使用唯一的`命名空间:路径`作为ID。
- `.usableInEquipment(true)`允许气密盔甲、手持钻和伸缩臂使用该气体，默认值为`false`。
- <span id="gas-tags"></span><span id="gas-tag-example"></span>要让配方接受多种气体，见[气体标签](./gas-tags.md)。

## 名称与外观 {#gas-settings}

- `.displayName(name)`设置默认显示名称。
- `.translationKey(key)`使用`gas.命名空间.路径`格式。
- `.tint(color)`设置图标颜色，必须为$[\mathtt{0x000000}, \mathtt{0xFFFFFF}]$内的整数。默认值为`0xFFFFFF`（白色）。
- `.alpha(opacity)`设置不透明度，必须为$[0, 255]$内的整数：0为透明，255为不透明。默认值为`255`。
- `.defaultTexture()`设置为默认图标。默认图标为`createcraftedbeginning:gas/icon`。
- `.texture(spriteId)`使用图集中的贴图ID设置为指定的图标。

## 示例 {#examples}

### 注册紫辉空气 {#violet-air}

```js
StartupEvents.registry('createcraftedbeginning:gas', event => {
    // 紫辉空气：将默认图标染为紫色
    event.create('tutorial:violet_air')
        .translationKey('gas.tutorial.violet_air')
        .displayName('Violet Air')
        .tint(0xA070E8)
        .alpha(220)
})
```

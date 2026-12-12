# Contributing item settings / 贡献物品口渴配置

<details open>
<summary>English</summary>

## What these settings do

These files tell Thirst Was Reclaimed how much hydration and quenching to restore when a player consumes a listed item. Hydration fills the visible thirst bar. Quenching is the reserve used before the bar starts draining.

Servers with remote item settings enabled fetch these files after startup for the mods they have installed. Local item settings and values registered through the mod API take precedence, followed by these files and then keyword detection. The local blacklist can exclude an item.

If GitHub cannot be reached, the server can fetch the files from the [Gitee mirror](https://gitee.com/mlus/ThirstWasReclaimed/tree/master/item-settings).

To disable remote item settings, set `enableRemoteItemSettings = false` under `[Remote]` in `config/thirst/item_settings.toml` and restart the server.

## How to contribute

Add or edit `item-settings/<mod_id>.json`. Use the mod ID for the filename, such as `farmersdelight.json` for Farmer's Delight.

```json
{
  "apple_cider": [8, 13],
  "melon_juice": [8, 13],
  "pumpkin_slice": [2, 1]
}
```

- Use the item ID's path as the key and list each item once. For `farmersdelight:apple_cider`, write `apple_cider` in `farmersdelight.json`. Use registry IDs so the settings work across languages.
- Write the values as `[hydration, quenching]`, with two integers.

Open a pull request against the repository's default branch with your JSON changes. Include the mod version you used to check the item IDs. GitHub Actions updates `index-v2.json` automatically after the changes land.

</details>

<details>
<summary>简体中文</summary>

## 这些配置有什么用

这些配置告诉 Thirst Was Reclaimed，玩家食用或饮用某个物品时能恢复多少补水值和解渴值。补水值会填充界面上的口渴条，解渴值会在口渴条开始下降前先被消耗。

开启远程物品配置后，服务端会在启动后为已安装的模组获取对应的配置。服务端优先使用本地物品配置和模组通过 API 注册的值，其次使用这里的远程配置，最后才使用关键词识别。本地黑名单可以排除指定物品。

GitHub 无法访问时，服务端可以从 [Gitee 镜像](https://gitee.com/mlus/ThirstWasReclaimed/tree/master/item-settings) 获取配置。

如果想关闭远程物品配置，在 `config/thirst/item_settings.toml` 的 `[Remote]` 段中设置 `enableRemoteItemSettings = false`，然后重启服务端。

## 如何贡献

新增或编辑 `item-settings/<mod_id>.json`。文件名使用模组 ID，例如 Farmer’s Delight 对应 `farmersdelight.json`。

```json
{
  "apple_cider": [8, 13],
  "melon_juice": [8, 13],
  "pumpkin_slice": [2, 1]
}
```

- 键填写物品注册 ID 的路径部分。例如 `farmersdelight:apple_cider` 在 `farmersdelight.json` 中写为 `apple_cider`。每个物品只写一次。
- 值按 `[补水值, 解渴值]` 的顺序填写两个整数。

将 JSON 改动提交到仓库默认分支的 Pull Request，并注明你核对物品 ID 时使用的模组版本。合并后，GitHub Actions 会自动更新 `index-v2.json`。

</details>

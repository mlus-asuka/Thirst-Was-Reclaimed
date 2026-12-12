# Contributing item settings

Add or edit `item-settings/<mod_id>.json` to give a mod's items hydration and quenching values in Thirst Was Reclaimed. Use the mod ID for the filename, such as `farmersdelight.json` for Farmer's Delight.

```json
{
  "apple_cider": [8, 13],
  "melon_juice": [8, 13],
  "pumpkin_slice": [2, 1]
}
```

- Use the item ID's path as the key and list each item once. For `farmersdelight:apple_cider`, write `apple_cider` in `farmersdelight.json`. Use registry IDs so the settings work across languages.
- Write the values as `[hydration, quenching]`, with two integers. Hydration fills the visible thirst bar, and quenching is the reserve used before the bar starts draining.

Open a pull request against the repository's default branch with your JSON changes. Include the mod version you used to check the item IDs. GitHub Actions updates `index-v2.json` automatically after the changes land.

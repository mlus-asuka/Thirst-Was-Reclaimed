package cn.mlus.thirst.foundation.config;


import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

public class ItemSettingsConfig
{
    private static final ModConfigSpec SPEC;
    public static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.ConfigValue<List<? extends List<?>>> DRINKS;
    public static final ModConfigSpec.ConfigValue<List<? extends List<?>>> FOODS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> ITEMS_BLACKLIST;
    public static final ModConfigSpec.BooleanValue ENABLE_REMOTE_ITEM_SETTINGS;

    static
    {
        BUILDER.push("Drinks")
                .comment("Defines items that will recover thirst when drunk",
                        "Format: [[\"item-id-1\", hydration-amount, quenching-amount], [\"item-id-2\", hydration-amount, quenching-amount], ...etc]");
        DRINKS = BUILDER
                .defineListAllowEmpty("drinks", List.of(
                        List.of("minecraft:milk_bucket", 10, 12),
                        List.of("minecraft:potion", 6, 8),
                        List.of("thirst:terracotta_water_bowl", 4, 5)
                ), ItemSettingsConfig::isThirstEntry);

        BUILDER.pop();

        BUILDER.push("Foods")
                .comment("Defines items that will recover thirst when eaten",
                        "Format: [[\"item-id-1\", hydration-amount, quenching-amount], [\"item-id-2\", hydration-amount, quenching-amount], ...etc]");
        FOODS = BUILDER
                .defineListAllowEmpty("foods", List.of(
                        List.of("minecraft:apple", 2, 3),
                        List.of("minecraft:beetroot", 1, 2),
                        List.of("minecraft:beetroot_soup", 5, 7),
                        List.of("minecraft:carrot", 1, 2),
                        List.of("minecraft:chorus_fruit", 2, 3),
                        List.of("minecraft:enchanted_golden_apple", 2, 3),
                        List.of("minecraft:glow_berries", 1, 2),
                        List.of("minecraft:golden_apple", 2, 3),
                        List.of("minecraft:golden_carrot", 1, 2),
                        List.of("minecraft:honey_bottle", 3, 3),
                        List.of("minecraft:melon_slice", 4, 5),
                        List.of("minecraft:mushroom_stew", 2, 3),
                        List.of("minecraft:popped_chorus_fruit", 1, 2),
                        List.of("minecraft:rabbit_stew", 2, 3),
                        List.of("minecraft:sweet_berries", 1, 2)
                ), ItemSettingsConfig::isThirstEntry);

        BUILDER.pop();

        BUILDER.push("Blacklist");

        ITEMS_BLACKLIST = BUILDER.comment("A mod may have added thirst compatibility to an item via code. If you want to edit the thirst values",
                "of that item, add an entry in one of the first two lists. If instead you want to remove thirst support for that item, add an entry in this list",
                "Format: [\"examplemod:example_item_1\", \"examplemod:example_item_2\"]")
                .defineListAllowEmpty("itemsBlacklist", List.of(), it -> it instanceof String);

        BUILDER.pop();

        BUILDER.push("Remote");
        ENABLE_REMOTE_ITEM_SETTINGS = BUILDER
                .comment("Check GitHub for item settings for installed mods after the server starts")
                .define("enableRemoteItemSettings", true);
        BUILDER.pop();

        SPEC = BUILDER.build();
    }

    private static boolean isThirstEntry(Object it)
    {
        return it instanceof List<?> entry &&
                entry.size() == 3 &&
                entry.getFirst() instanceof String &&
                entry.get(1) instanceof Number &&
                entry.get(2) instanceof Number;
    }

    public static void setup(ModContainer modContainer)
    {
        Path configPath = FMLPaths.CONFIGDIR.get();
        Path configFolder = Paths.get(configPath.toAbsolutePath().toString(), "thirst");

        try
        {
            Files.createDirectory(configFolder);
        }
        catch (Exception ignored) {}

        modContainer.registerConfig(ModConfig.Type.COMMON, SPEC, "thirst/item_settings.toml");
    }
}

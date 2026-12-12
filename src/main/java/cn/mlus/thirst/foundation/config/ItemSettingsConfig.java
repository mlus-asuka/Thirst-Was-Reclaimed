package cn.mlus.thirst.foundation.config;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

public class ItemSettingsConfig
{
    private static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.ConfigValue<List<? extends List<?>>> DRINKS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends List<?>>> FOODS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> ITEMS_BLACKLIST;
    public static final ForgeConfigSpec.BooleanValue ENABLE_REMOTE_ITEM_SETTINGS;


    static
    {
        BUILDER.push("Drinks")
                .comment("Defines items that will recover thirst when drunk",
                        "Format: [[\"item-id-1\", hydration-amount, quenching-amount], [\"item-id-2\", hydration-amount, quenching-amount], ...etc]");
        DRINKS = BUILDER
                .defineListAllowEmpty("drinks", List.of(), ItemSettingsConfig::isThirstEntry);

        BUILDER.pop();

        BUILDER.push("Foods")
                .comment("Defines items that will recover thirst when eaten",
                        "Format: [[\"item-id-1\", hydration-amount, quenching-amount], [\"item-id-2\", hydration-amount, quenching-amount], ...etc]");
        FOODS = BUILDER
                .defineListAllowEmpty("foods", List.of(), ItemSettingsConfig::isThirstEntry);

        BUILDER.pop();

        BUILDER.push("Blacklist");

        ITEMS_BLACKLIST = BUILDER.comment("A mod may have added thirst compatibility to an item via code. If you want to edit the thirst values",
                "of that item, add an entry in one of the first two lists. If instead you want to remove thirst support for that item, add an entry in this list",
                "Format: [\"examplemod:example_item_1\", \"examplemod:example_item_2\"]")
                .defineListAllowEmpty("itemsBlacklist", List.of(), it -> it instanceof String);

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
                entry.get(0) instanceof String &&
                entry.get(1) instanceof Number &&
                entry.get(2) instanceof Number;
    }

    public static void setup(FMLJavaModLoadingContext context)
    {
        Path configPath = FMLPaths.CONFIGDIR.get();
        Path configFolder = Paths.get(configPath.toAbsolutePath().toString(), "thirst");

        try
        {
            Files.createDirectory(configFolder);
        }
        catch (Exception ignored) {}

        context.registerConfig(ModConfig.Type.COMMON, SPEC, "thirst/item_settings.toml");
    }
}

package cn.mlus.thirst.api;

import cn.mlus.thirst.compat.supernatural.SupernaturalHelper;
import cn.mlus.thirst.content.purity.ContainerWithPurity;
import cn.mlus.thirst.content.purity.WaterPurity;
import cn.mlus.thirst.foundation.common.event.RegisterThirstValueEvent;
import cn.mlus.thirst.foundation.common.event.ThirstEventFactory;
import cn.mlus.thirst.foundation.config.CommonConfig;
import cn.mlus.thirst.foundation.config.ContainerConfig;
import cn.mlus.thirst.foundation.config.ItemSettingsConfig;
import cn.mlus.thirst.foundation.config.KeyWordConfig;
import cn.mlus.thirst.foundation.util.ConfigHelper;
import cn.mlus.thirst.foundation.util.LoadedValue;
import com.momosoftworks.coldsweat.api.util.Temperature;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraftforge.fml.ModList;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ThirstHelper
{
    private static boolean useColdSweatCaps = false;
    private static final float MODIFIER_HARSHNESS = 0.5f;
    public static volatile Map<Item, Number[]> VALID_DRINKS = new ConcurrentHashMap<>(
            ConfigHelper.getItemsWithValues(ItemSettingsConfig.DRINKS.get()));
    public static volatile Map<Item, Number[]> VALID_FOODS = new ConcurrentHashMap<>(
            ConfigHelper.getItemsWithValues(ItemSettingsConfig.FOODS.get()));

    public static List<Item> containers = LoadedValue.of(() -> ConfigHelper
                    .getItems(ContainerConfig.CONTAINERS.get()))
            .get();

    public static List<String> ITEMS_BLACKLIST = new ArrayList<>(ItemSettingsConfig.ITEMS_BLACKLIST.get());

    private static String syncedSettingsHash = "";
    private static final Map<Item, Number[]> keywordValues = new HashMap<>();
    private static final Map<FoodProperties, Integer> remoteDrinkNutrition = new HashMap<>();

    public static void init(){
        synchronized (ThirstHelper.class)
        {
            VALID_DRINKS = new ConcurrentHashMap<>(ConfigHelper.getItemsWithValues(ItemSettingsConfig.DRINKS.get()));
            VALID_FOODS = new ConcurrentHashMap<>(ConfigHelper.getItemsWithValues(ItemSettingsConfig.FOODS.get()));
            ITEMS_BLACKLIST = new ArrayList<>(ItemSettingsConfig.ITEMS_BLACKLIST.get());
            keywordValues.clear();
            enableKeywordConfig = KeyWordConfig.ENABLE_KEYWORD_CONFIG.get();
            keywordBlackList = KeyWordConfig.KEYWORD_BLACKLIST.get();
            keywordDrink = KeyWordConfig.KEYWORD_DRINK.get();
            keywordSoup = KeyWordConfig.KEYWORD_SOUP.get();
            keywordFruit = KeyWordConfig.KEYWORD_FRUIT.get();
            defaultDrinkHydration = KeyWordConfig.getDrinkHydration();
            defaultDrinkQuenched = KeyWordConfig.getDrinkQuenchness();
            defaultSoupHydration = KeyWordConfig.getSoupHydration();
            defaultSoupQuenched = KeyWordConfig.getSoupQuenchness();
            defaultFruitHydration = KeyWordConfig.getFruitHydration();
            defaultFruitQuenched = KeyWordConfig.getFruitQuenchness();
        }
        ThirstEventFactory.onRegisterThirstValue();
        for (Item item : containers){
            if(item.equals(Items.AIR))
                continue;
            WaterPurity.addContainer(new ContainerWithPurity(new ItemStack(item)));
        }

        VALID_DRINKS.keySet().forEach(ThirstHelper::applyDrinkNutrition);
    }

    public static synchronized boolean applyRemoteItemSetting(Item item, boolean drink, int thirst, int quenched)
    {
        if (ITEMS_BLACKLIST.contains(item.toString()))
            return false;

        Number[] keyword = keywordValues.get(item);
        Number[] currentDrink = VALID_DRINKS.get(item);
        Number[] currentFood = VALID_FOODS.get(item);
        if ((currentDrink != null && currentDrink != keyword) || (currentFood != null && currentFood != keyword))
            return false;

        Map<Item, Number[]> target = drink ? VALID_DRINKS : VALID_FOODS;
        Map<Item, Number[]> other = drink ? VALID_FOODS : VALID_DRINKS;
        target.put(item, new Number[]{thirst, quenched});
        if (keyword != null)
        {
            other.remove(item, keyword);
            keywordValues.remove(item);
        }
        if (drink && !CommonConfig.ENABLE_DRINKS_NUTRITION.get())
        {
            FoodProperties food = item.getFoodProperties();
            if (food != null)
            {
                remoteDrinkNutrition.putIfAbsent(food, food.nutrition);
                food.nutrition = 0;
            }
        }
        return true;
    }

    public static void restoreRemoteDrinkNutrition()
    {
        remoteDrinkNutrition.forEach((food, nutrition) -> food.nutrition = nutrition);
        remoteDrinkNutrition.clear();
    }

    private static void applyDrinkNutrition(Item item)
    {
        if (item.getFoodProperties() != null && !CommonConfig.ENABLE_DRINKS_NUTRITION.get())
            item.getFoodProperties().nutrition = 0;
    }

    public static boolean enableKeywordConfig = KeyWordConfig.ENABLE_KEYWORD_CONFIG.get();
    public static String keywordBlackList = KeyWordConfig.KEYWORD_BLACKLIST.get();
    public static String keywordDrink = KeyWordConfig.KEYWORD_DRINK.get();
    public static String keywordSoup = KeyWordConfig.KEYWORD_SOUP.get();
    public static String keywordFruit = KeyWordConfig.KEYWORD_FRUIT.get();
    public static int defaultDrinkHydration = KeyWordConfig.getDrinkHydration();
    public static int defaultDrinkQuenched = KeyWordConfig.getDrinkQuenchness();
    public static int defaultSoupHydration = KeyWordConfig.getSoupHydration();
    public static int defaultSoupQuenched = KeyWordConfig.getSoupQuenchness();
    public static int defaultFruitHydration = KeyWordConfig.getFruitHydration();
    public static int defaultFruitQuenched = KeyWordConfig.getFruitQuenchness();

    public static boolean itemRestoresThirst(ItemStack itemStack)
    {
        return isDrink(itemStack) ||
                isFood(itemStack) || checkKeywords(itemStack);
    }

    public static boolean playerRestoresThirst(ItemStack itemStack, Player player)
    {
        if (ModList.get().isLoaded("supernatural"))
        {
            return SupernaturalHelper.canDrinkItem(itemStack, player);
        }
        return true;
    }

    public static boolean isDrink(ItemStack itemStack)
    {
        return !ITEMS_BLACKLIST.contains(itemStack.getItem().toString()) &&
                VALID_DRINKS.containsKey(itemStack.getItem());
    }


    public static boolean isFood(ItemStack itemStack)
    {
        return !ITEMS_BLACKLIST.contains(itemStack.getItem().toString()) &&
                VALID_FOODS.containsKey(itemStack.getItem());
    }

    /**
     * Subscribe #{@link RegisterThirstValueEvent} to use the api.
     * */
    @Deprecated
    @SuppressWarnings("unused")
    public static void addFood(Item item, int thirst, int quenched) {}

    /**
     * Subscribe #{@link RegisterThirstValueEvent} to use the api.
     * */
    @Deprecated
    @SuppressWarnings("unused")
    public static void addDrink(Item item, int thirst, int quenched) {}

    public static int getThirst(ItemStack itemStack)
    {
        return getItemValues(itemStack.getItem())[0].intValue();
    }

    public static int getQuenched(ItemStack itemStack)
    {
        return getItemValues(itemStack.getItem())[1].intValue();
    }

    private static synchronized Number[] getItemValues(Item item)
    {
        Number[] drink = VALID_DRINKS.get(item);
        return drink != null ? drink : VALID_FOODS.get(item);
    }

    public static int getPurity(ItemStack item)
    {
        return WaterPurity.getPurity(item);
    }

    public static synchronized void applySyncedItemSettings(
            Map<Item, Number[]> drinks,
            Map<Item, Number[]> foods,
            List<String> blacklist,
            boolean keywordEnabled,
            String syncedKeywordBlacklist,
            String syncedKeywordDrink,
            String syncedKeywordSoup,
            String syncedKeywordFruit,
            int syncedDrinkHydration,
            int syncedDrinkQuenched,
            int syncedSoupHydration,
            int syncedSoupQuenched,
            int syncedFruitHydration,
            int syncedFruitQuenched
    )
    {
        VALID_DRINKS = drinks;
        VALID_FOODS = foods;
        keywordValues.clear();
        ITEMS_BLACKLIST = new ArrayList<>(blacklist);
        enableKeywordConfig = keywordEnabled;
        keywordBlackList = syncedKeywordBlacklist;
        keywordDrink = syncedKeywordDrink;
        keywordSoup = syncedKeywordSoup;
        keywordFruit = syncedKeywordFruit;
        defaultDrinkHydration = syncedDrinkHydration;
        defaultDrinkQuenched = syncedDrinkQuenched;
        defaultSoupHydration = syncedSoupHydration;
        defaultSoupQuenched = syncedSoupQuenched;
        defaultFruitHydration = syncedFruitHydration;
        defaultFruitQuenched = syncedFruitQuenched;
    }

    public static void applySyncedContainers(List<Item> syncedContainers)
    {
        containers = new ArrayList<>(syncedContainers);
    }

    public static boolean hasSyncedSettingsHash(String settingsHash)
    {
        return syncedSettingsHash.equals(settingsHash);
    }

    public static void applySyncedSettingsHash(String settingsHash)
    {
        syncedSettingsHash = settingsHash;
    }

    public static void shouldUseColdSweatCaps(boolean should)
    {
        useColdSweatCaps = should;
    }
    public static float getExhaustionFireProtModifier(Player player)
    {
        final float perLevelMultiplier = 0.0625f;
        int totalLevels = EnchantmentHelper.getDamageProtection(player.getArmorSlots(), player.damageSources().onFire()) / 2;
        //In some situations, the player can have more than 12 levels of fire protection due to some bugs
        if(totalLevels>12) totalLevels=12;
        return 1.0f - ((totalLevels * perLevelMultiplier) * 0.75f);
    }

    public static float getExhaustionFireResistanceModifier(Player player){
        if(player.hasEffect(MobEffects.FIRE_RESISTANCE)){
            return (float) CommonConfig.FIRE_RESISTANCE_DEHYDRATION.get() /100;
        }else return 1.0f;
    }

    /**
     * Calculates the thirst depletion speed modifier based on the player's
     * temperature and humidity. If the mod "Cold Sweat" is present, the temperature used is
     * the one calculated from the mod, otherwise both parameters are entirely
     * dependent on the biome the player is standing in.
     */
    public static float getExhaustionBiomeModifier(Player player)
    {
        BlockPos pos = player.getOnPos();
        Level level = player.level();

        if(level.dimensionType().ultraWarm())
            return CommonConfig.NETHER_THIRST_DEPLETION_MODIFIER.get().floatValue();
        else
        {
            Biome biome = level.getBiome(pos).value();

            //humidity range: 0 - 0.8 == 0.8 midpoint: 0.4
            float humidity = biome.getModifiedClimateSettings().downfall() + 0.6f;
            if(humidity <= 0.6)
                humidity += 0.5f;

            //temperature range: -0.8 - 2 == 2.8 midpoint: 0.8
            float temp = biome.getBaseTemperature() + 0.2f;

            if(useColdSweatCaps)
                {
                    temp = (float) (Temperature.get(player, Temperature.Type.BODY) / 100f);
                }
            else
            {
                if(temp <= 0)
                    temp = (float) Math.exp(temp);
                else if(temp > 1)
                    temp /= 2;
            }

            float thirstModifier = CommonConfig.THIRST_DEPLETION_MODIFIER.get().floatValue() * (temp  / humidity);

            if(thirstModifier < 1)
            {
                float modifierOffset = 1 - thirstModifier;
                modifierOffset *= MODIFIER_HARSHNESS;
                thirstModifier = 1 - modifierOffset;
            }

            return thirstModifier;
        }
    }

    /**
     * Function from Thirst Was Remade, handles water items added from the
     * keyword config file
     * @param itemStack item to be checked
     * @return if the item contains water
     */

    private static synchronized boolean checkKeywords(ItemStack itemStack)
    {
        if (ITEMS_BLACKLIST.contains(itemStack.getItem().toString()))
            return false;

        if (isDrink(itemStack) || isFood(itemStack))
            return true;

        if (!enableKeywordConfig)
            return false;

        if(!itemStack.isEdible())
            return false;

        String pattern = keywordBlackList;
        Matcher matcher = Pattern.compile(pattern, Pattern.CASE_INSENSITIVE)
                .matcher(itemStack.getDescriptionId());

        if(matcher.find())
            return false;

        pattern = keywordDrink;
        matcher = Pattern.compile(pattern, Pattern.CASE_INSENSITIVE)
                .matcher(itemStack.getDescriptionId());

        boolean hasWater=matcher.find();
        if(hasWater)
        {
            putKeywordValue(itemStack.getItem(), VALID_DRINKS, defaultDrinkHydration, defaultDrinkQuenched);
            return true;
        }

        pattern = keywordSoup;
        matcher = Pattern.compile(pattern, Pattern.CASE_INSENSITIVE)
                .matcher(itemStack.getDescriptionId());

        hasWater=matcher.find();
        if(hasWater)
        {
            putKeywordValue(itemStack.getItem(), VALID_FOODS, defaultSoupHydration, defaultSoupQuenched);
            return true;
        }

        pattern = keywordFruit;
        matcher = Pattern.compile(pattern, Pattern.CASE_INSENSITIVE)
                .matcher(itemStack.getDescriptionId());

        hasWater = matcher.find();
        if(hasWater)
            putKeywordValue(itemStack.getItem(), VALID_FOODS, defaultFruitHydration, defaultFruitQuenched);

        return hasWater;
    }

    private static void putKeywordValue(Item item, Map<Item, Number[]> settings, int thirst, int quenched)
    {
        Number[] values = {thirst, quenched};
        settings.put(item, values);
        keywordValues.put(item, values);
    }
}

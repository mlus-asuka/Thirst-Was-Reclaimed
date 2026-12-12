package cn.mlus.thirst.foundation.config;

import cn.mlus.thirst.api.ThirstHelper;
import cn.mlus.thirst.foundation.network.ThirstModPacketHandler;
import cn.mlus.thirst.foundation.network.message.ItemSettingsHashMessage;
import cn.mlus.thirst.foundation.network.message.ItemSettingsSyncMessage;
import com.google.gson.*;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

public final class RemoteItemSettings
{
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String SOURCE = "https://raw.githubusercontent.com/mlus-asuka/Thirst-Was-Reclaimed/HEAD/item-settings/";
    private static final int MAX_FILE_BYTES = 256 * 1024;
    private static final int TIMEOUT_MS = 4000;

    private RemoteItemSettings() {}

    public static void loadAfterStart(MinecraftServer server)
    {
        if (!ItemSettingsConfig.ENABLE_REMOTE_ITEM_SETTINGS.get())
            return;

        List<String> modIds = ModList.get().getMods().stream().map(mod -> mod.getModId()).toList();
        Path cache = FMLPaths.CONFIGDIR.get().resolve("thirst/remote-item-settings");
        Thread worker = new Thread(() ->
        {
            List<Setting> settings = load(server, modIds, cache);
            if (!settings.isEmpty() && server.isRunning())
                server.execute(() -> apply(server, settings));
        }, "Thirst remote item settings");
        worker.setDaemon(true);
        worker.start();
    }

    private static List<Setting> load(MinecraftServer server, List<String> modIds, Path cache)
    {
        JsonObject index;
        try
        {
            index = parseObject(download("index-v1.json"));
        }
        catch (IOException | JsonParseException | IllegalStateException exception)
        {
            LOGGER.warn("Could not read remote item settings index: {}", exception.getMessage());
            return List.of();
        }

        List<Setting> settings = new ArrayList<>();
        for (String modId : modIds)
        {
            if (!server.isRunning())
                break;
            JsonElement entry = index.get(modId);
            if (!(entry instanceof JsonPrimitive hash) || !hash.isString()
                    || !hash.getAsString().matches("[0-9a-f]{64}") || !modId.matches("[a-z0-9_]+"))
                continue;
            try
            {
                settings.addAll(loadMod(modId, hash.getAsString(), cache));
            }
            catch (IOException | JsonParseException | IllegalStateException | IllegalArgumentException | ArithmeticException exception)
            {
                LOGGER.warn("Skipping remote item settings for {}: {}", modId, exception.getMessage());
            }
        }
        return settings;
    }

    private static List<Setting> loadMod(String modId, String expectedHash, Path cache) throws IOException
    {
        String fileName = modId + ".json";
        Path cachedFile = cache.resolve(fileName);
        if (Files.isRegularFile(cachedFile))
        {
            byte[] cached = null;
            try (InputStream input = Files.newInputStream(cachedFile))
            {
                cached = readLimited(input);
            }
            catch (IOException exception)
            {
                LOGGER.debug("Could not read cached item settings for {}", modId, exception);
            }
            if (cached != null && sha256(cached).equals(expectedHash))
                return parseSettings(modId, cached);
        }

        byte[] downloaded = download(fileName);
        if (!sha256(downloaded).equals(expectedHash))
            throw new IOException("SHA-256 does not match the index");

        List<Setting> settings = parseSettings(modId, downloaded);
        try
        {
            Files.createDirectories(cache);
            Path temporary = Files.createTempFile(cache, modId + "-", ".tmp");
            try
            {
                Files.write(temporary, downloaded);
                try
                {
                    Files.move(temporary, cachedFile, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                }
                catch (AtomicMoveNotSupportedException exception)
                {
                    Files.move(temporary, cachedFile, StandardCopyOption.REPLACE_EXISTING);
                }
            }
            finally
            {
                Files.deleteIfExists(temporary);
            }
        }
        catch (IOException exception)
        {
            LOGGER.warn("Could not cache remote item settings for {}: {}", modId, exception.getMessage());
        }
        return settings;
    }

    private static byte[] download(String fileName) throws IOException
    {
        HttpURLConnection connection = (HttpURLConnection) URI.create(SOURCE + fileName).toURL().openConnection();
        connection.setConnectTimeout(TIMEOUT_MS);
        connection.setReadTimeout(TIMEOUT_MS);
        connection.setInstanceFollowRedirects(false);
        try
        {
            int status = connection.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK)
                throw new IOException("HTTP " + status);
            try (InputStream input = connection.getInputStream())
            {
                return readLimited(input);
            }
        }
        finally
        {
            connection.disconnect();
        }
    }

    private static byte[] readLimited(InputStream input) throws IOException
    {
        byte[] data = input.readNBytes(MAX_FILE_BYTES + 1);
        if (data.length > MAX_FILE_BYTES)
            throw new IOException("Item settings file exceeds " + MAX_FILE_BYTES + " bytes");
        return data;
    }

    private static String sha256(byte[] data)
    {
        try
        {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        }
        catch (NoSuchAlgorithmException exception)
        {
            throw new IllegalStateException(exception);
        }
    }

    private static JsonObject parseObject(byte[] data)
    {
        return JsonParser.parseString(new String(data, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static List<Setting> parseSettings(String modId, byte[] data)
    {
        JsonObject object = parseObject(data);
        List<Setting> settings = new ArrayList<>();
        readSection(modId, object.get("drinks"), true, settings);
        readSection(modId, object.get("foods"), false, settings);
        return settings;
    }

    private static void readSection(String modId, JsonElement section, boolean drink, List<Setting> settings)
    {
        if (section == null)
            return;
        section.getAsJsonObject().entrySet().forEach(entry ->
        {
            ResourceLocation id = ResourceLocation.tryParse(modId + ":" + entry.getKey());
            if (id == null || id.getPath().isEmpty())
                throw new JsonParseException("Invalid item path: " + entry.getKey());
            JsonArray values = entry.getValue().getAsJsonArray();
            if (values.size() != 2)
                throw new JsonParseException("Expected two values for " + id);
            settings.add(new Setting(id, drink, readInt(values.get(0)), readInt(values.get(1))));
        });
    }

    private static int readInt(JsonElement element)
    {
        if (element instanceof JsonPrimitive number && number.isNumber())
            return number.getAsBigDecimal().intValueExact();
        throw new JsonParseException("Expected an integer");
    }

    private static void apply(MinecraftServer server, List<Setting> settings)
    {
        if (ServerLifecycleHooks.getCurrentServer() != server || !server.isRunning()
                || !ItemSettingsConfig.ENABLE_REMOTE_ITEM_SETTINGS.get())
            return;

        boolean changed = false;
        for (Setting setting : settings)
        {
            Item item = ForgeRegistries.ITEMS.getValue(setting.id());
            if (item != null && item != Items.AIR)
                changed |= ThirstHelper.applyRemoteItemSetting(item, setting.drink(), setting.thirst(), setting.quenched());
        }
        if (changed && !server.getPlayerList().getPlayers().isEmpty())
        {
            ItemSettingsHashMessage hash = new ItemSettingsHashMessage(ItemSettingsSyncMessage.createHash());
            ThirstModPacketHandler.INSTANCE.send(PacketDistributor.ALL.noArg(), hash);
        }
    }

    private record Setting(ResourceLocation id, boolean drink, int thirst, int quenched) {}
}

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
    private static final String GITHUB = "https://raw.githubusercontent.com/mlus-asuka/Thirst-Was-Reclaimed/HEAD/item-settings/";
    private static final String GITEE = "https://gitee.com/mlus/ThirstWasReclaimed/raw/master/item-settings/";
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
        RemoteIndex index = loadIndex();
        if (index == null)
            return List.of();

        List<Setting> settings = new ArrayList<>();
        for (String modId : modIds)
        {
            if (!server.isRunning())
                break;
            JsonElement entry = index.hashes().get(modId);
            if (!(entry instanceof JsonPrimitive hash) || !hash.isString()
                    || !hash.getAsString().matches("[0-9a-f]{64}") || !modId.matches("[a-z0-9_]+"))
                continue;
            try
            {
                settings.addAll(loadMod(index.source(), modId, hash.getAsString(), cache));
            }
            catch (IOException | JsonParseException | IllegalStateException | IllegalArgumentException | ArithmeticException exception)
            {
                LOGGER.warn("Skipping remote item settings for {}: {}", modId, exception.getMessage());
            }
        }
        return settings;
    }

    private static RemoteIndex loadIndex()
    {
        for (String source : List.of(GITHUB, GITEE))
        {
            try
            {
                JsonObject hashes = parseObject(download(source, "index-v2.json"));
                return new RemoteIndex(source, hashes);
            }
            catch (IOException | JsonParseException | IllegalStateException exception)
            {
                LOGGER.debug("Could not read remote item settings index from {}", source, exception);
            }
        }
        LOGGER.warn("Could not read the remote item settings index from GitHub or Gitee");
        return null;
    }

    private static List<Setting> loadMod(String source, String modId, String expectedHash, Path cache) throws IOException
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

        byte[] downloaded = downloadMod(source, fileName, expectedHash);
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

    private static byte[] downloadMod(String source, String fileName, String expectedHash) throws IOException
    {
        try
        {
            return downloadVerified(source, fileName, expectedHash);
        }
        catch (IOException exception)
        {
            if (source.equals(GITEE))
                throw exception;
            LOGGER.debug("Trying the Gitee mirror for {}", fileName, exception);
            return downloadVerified(GITEE, fileName, expectedHash);
        }
    }

    private static byte[] downloadVerified(String source, String fileName, String expectedHash) throws IOException
    {
        byte[] data = download(source, fileName);
        if (!sha256(data).equals(expectedHash))
            throw new IOException("SHA-256 does not match the index");
        return data;
    }

    private static byte[] download(String source, String fileName) throws IOException
    {
        return download(URI.create(source + fileName), source.equals(GITEE));
    }

    private static byte[] download(URI url, boolean allowGiteeRedirect) throws IOException
    {
        HttpURLConnection connection = (HttpURLConnection) url.toURL().openConnection();
        connection.setConnectTimeout(TIMEOUT_MS);
        connection.setReadTimeout(TIMEOUT_MS);
        connection.setInstanceFollowRedirects(false);
        try
        {
            int status = connection.getResponseCode();
            if (allowGiteeRedirect && (status == 301 || status == 302 || status == 303 || status == 307 || status == 308))
            {
                String location = connection.getHeaderField("Location");
                URI redirect = parseGiteeRedirect(url, location);
                return download(redirect, false);
            }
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

    private static URI parseGiteeRedirect(URI url, String location) throws IOException
    {
        if (location == null)
            throw new IOException("Missing Gitee raw file redirect");
        URI redirect;
        try
        {
            redirect = url.resolve(location);
        }
        catch (IllegalArgumentException exception)
        {
            throw new IOException("Invalid Gitee raw file redirect");
        }
        if (!"https".equalsIgnoreCase(redirect.getScheme())
                || !"raw.giteeusercontent.com".equalsIgnoreCase(redirect.getHost())
                || redirect.getUserInfo() != null || (redirect.getPort() != -1 && redirect.getPort() != 443))
            throw new IOException("Unexpected Gitee raw file redirect");
        return redirect;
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
        List<Setting> settings = new ArrayList<>();
        for (var entry : parseObject(data).entrySet())
        {
            ResourceLocation id = ResourceLocation.tryParse(modId + ":" + entry.getKey());
            if (id == null || id.getPath().isEmpty())
                throw new JsonParseException("Invalid item path: " + entry.getKey());
            JsonArray values = entry.getValue().getAsJsonArray();
            if (values.size() != 2)
                throw new JsonParseException("Expected two values for " + id);
            settings.add(new Setting(id, readInt(values.get(0)), readInt(values.get(1))));
        }
        return settings;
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
                changed |= ThirstHelper.applyRemoteItemSetting(item, setting.thirst(), setting.quenched());
        }
        if (changed && !server.getPlayerList().getPlayers().isEmpty())
        {
            ItemSettingsHashMessage hash = new ItemSettingsHashMessage(ItemSettingsSyncMessage.createHash());
            ThirstModPacketHandler.INSTANCE.send(PacketDistributor.ALL.noArg(), hash);
        }
    }

    private record RemoteIndex(String source, JsonObject hashes) {}

    private record Setting(ResourceLocation id, int thirst, int quenched) {}
}

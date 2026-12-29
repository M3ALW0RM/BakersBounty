package com.mcmodders.foodways.playtest;

import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Writes down what players do, to see where a playtest took long or got stuck: one row for each action, in
 * playtest/(world).csv in the game folder. It is never sent anywhere. Food mods call {@link #record} for their own
 * steps, and PlaytestEvents records what any mod's food goes through.
 */
public final class PlaytestLog {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String HEADER = "time,minutes,day,clock,player,action,what,details,x,y,z\n";
    private static final int TICKS_PER_DAY = 24000;

    private static final ModConfigSpec.Builder CONFIG = new ModConfigSpec.Builder();
    /** On by itself only when the game is launched from the code. */
    private static final ModConfigSpec.BooleanValue ENABLED = CONFIG
            .comment("Write what players do to playtest/(world).csv in the game folder, for testing. Nothing is sent anywhere.")
            .define("playtestLog", !FMLEnvironment.production);
    public static final ModConfigSpec CONFIG_SPEC = CONFIG.build();

    @Nullable
    private static Writer writer;
    /** Set when writing went wrong, so the game goes on without the log. */
    private static boolean failed;

    private PlaytestLog() {
    }

    public static boolean isOn() {
        return ENABLED.get() && !failed;
    }

    /**
     * Adds a row. Does nothing on the client or when the log is off.
     *
     * @param player  who did it, or null if it happened by itself
     * @param pos     where, or null for where the player is
     * @param what    what it was done to: an item, a block or a word
     * @param details anything else worth knowing
     */
    public static void record(@Nullable Level level, @Nullable Player player, @Nullable BlockPos pos, String action, Object what, Object details) {
        if (level == null || level.isClientSide || !isOn()) {
            return;
        }
        long day = level.getDayTime() / TICKS_PER_DAY + 1;
        // Days start at 6:00
        long minuteOfDay = (level.getDayTime() % TICKS_PER_DAY * 60 / 1000 + 6 * 60) % (24 * 60);
        BlockPos at = pos != null ? pos : player != null ? player.blockPosition() : null;
        String row = String.join(",",
                LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
                String.format(Locale.ROOT, "%.2f", level.getGameTime() / 1200.0),
                Long.toString(day),
                String.format(Locale.ROOT, "%02d:%02d", minuteOfDay / 60, minuteOfDay % 60),
                player == null ? "" : quote(player.getGameProfile().getName()),
                quote(action.toLowerCase(Locale.ROOT)), quote(describe(what)), quote(describe(details)),
                at == null ? ",," : at.getX() + "," + at.getY() + "," + at.getZ());
        try {
            if (writer == null) {
                writer = open(getFile(level.getServer()));
            }
            writer.write(row + "\n");
            // Right away, so that a crash loses nothing
            writer.flush();
        } catch (IOException e) {
            LOGGER.error("The playtest log stopped", e);
            failed = true;
        }
    }

    /** One file for each world, which later sessions add to. */
    static Path getFile(MinecraftServer server) {
        Path world = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName();
        return FMLPaths.GAMEDIR.get().resolve("playtest").resolve(world + ".csv");
    }

    private static Writer open(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        boolean isNew = Files.notExists(file);
        Writer opened = Files.newBufferedWriter(file, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        if (isNew) {
            opened.write(HEADER);
        }
        return opened;
    }

    static void close() {
        try {
            if (writer != null) {
                writer.close();
            }
        } catch (IOException e) {
            LOGGER.error("Could not close the playtest log", e);
        }
        writer = null;
        failed = false;
    }

    private static String describe(Object thing) {
        return switch (thing) {
            case ItemStack stack -> describeStack(stack);
            case Item item -> BuiltInRegistries.ITEM.getKey(item).toString();
            case BlockState state -> BuiltInRegistries.BLOCK.getKey(state.getBlock())
                    + state.getValues().entrySet().stream().map(value -> " " + value.getKey().getName() + "=" + value.getValue())
                    .collect(Collectors.joining());
            default -> thing.toString();
        };
    }

    /** The amount and the item, and what mods wrote on it, such as how it was baked. */
    private static String describeStack(ItemStack stack) {
        if (stack.isEmpty()) {
            return "nothing";
        }
        DataComponentPatch patch = stack.getComponentsPatch();
        return stack.getCount() + " " + describe(stack.getItem()) + patch.entrySet().stream()
                .filter(entry -> isFromMod(BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(entry.getKey())))
                .map(PlaytestLog::describeComponent).collect(Collectors.joining());
    }

    private static String describeComponent(Map.Entry<DataComponentType<?>, Optional<?>> entry) {
        return " " + BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(entry.getKey()).getPath() + "="
                + entry.getValue().map(Object::toString).orElse("none");
    }

    static boolean isFromMod(@Nullable ResourceLocation id) {
        return id != null && !id.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE);
    }

    private static String quote(String text) {
        return text.matches("[^,\"\\r\\n]*") ? text : '"' + text.replace("\"", "\"\"").replaceAll("[\\r\\n]+", " ") + '"';
    }
}

package com.custom.gravestone.death;

import com.mojang.serialization.DataResult;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Mengelola persistensi riwayat kematian pemain di folder world:
 * &lt;world&gt;/deaths/&lt;playerUUID&gt;/&lt;deathId&gt;.dat
 */
public final class DeathManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("Gravestone");
    public static final LevelResource DEATHS_RESOURCE = new LevelResource("deaths");
    private static final Pattern UUID_DIR_PATTERN =
        Pattern.compile("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$");
    private static final Pattern DEATH_FILE_PATTERN =
        Pattern.compile("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.dat$");

    private DeathManager() {
    }

    public static Path getDeathsRoot(ServerLevel level) {
        return level.getServer().getWorldPath(DEATHS_RESOURCE);
    }

    public static Path getPlayerDeathsDir(ServerLevel level, UUID playerUuid) {
        return getDeathsRoot(level).resolve(playerUuid.toString());
    }

    public static Path getDeathFile(ServerLevel level, UUID playerUuid, UUID deathId) {
        return getPlayerDeathsDir(level, playerUuid).resolve(deathId.toString() + ".dat");
    }

    public static void saveDeath(ServerLevel level, DeathRecord death) {
        if (death == null || !death.isRealDeath()) {
            return;
        }
        Path file = getDeathFile(level, death.getPlayerUuid(), death.getId());
        try {
            Files.createDirectories(file.getParent());
            HolderLookup.Provider lookup = level.registryAccess();
            RegistryOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, lookup);
            DataResult<Tag> encoded = DeathRecord.CODEC.encodeStart(ops, death);
            Optional<Tag> tagOpt = encoded.resultOrPartial(err ->
                LOGGER.error("Gagal meng-encode DeathRecord {}: {}", death.getId(), err)
            );
            if (tagOpt.isPresent() && tagOpt.get() instanceof CompoundTag compound) {
                NbtIo.writeCompressed(compound, file);
            }
        } catch (IOException e) {
            LOGGER.error("Gagal menyimpan file kematian {}", file, e);
        }
    }

    public static DeathRecord getDeath(ServerLevel level, UUID playerUuid, UUID deathId) {
        if (playerUuid == null || deathId == null) {
            return null;
        }
        Path file = getDeathFile(level, playerUuid, deathId);
        return readDeathFile(file, level.registryAccess());
    }

    public static DeathRecord findDeathById(ServerLevel level, UUID deathId) {
        if (deathId == null) {
            return null;
        }
        Path root = getDeathsRoot(level);
        if (!Files.isDirectory(root)) {
            return null;
        }
        String expectedFileName = deathId + ".dat";
        try (DirectoryStream<Path> dirs = Files.newDirectoryStream(root)) {
            for (Path playerDir : dirs) {
                if (!Files.isDirectory(playerDir)) {
                    continue;
                }
                String dirName = playerDir.getFileName().toString();
                if (!UUID_DIR_PATTERN.matcher(dirName).matches()) {
                    continue;
                }
                Path candidate = playerDir.resolve(expectedFileName);
                if (Files.isRegularFile(candidate)) {
                    return readDeathFile(candidate, level.registryAccess());
                }
            }
        } catch (IOException e) {
            LOGGER.error("Gagal mencari death_id {} di {}", deathId, root, e);
        }
        return null;
    }

    public static List<DeathRecord> listDeaths(ServerLevel level, UUID playerUuid) {
        Path dir = getPlayerDeathsDir(level, playerUuid);
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        List<DeathRecord> deaths = new ArrayList<>();
        try (DirectoryStream<Path> files = Files.newDirectoryStream(dir)) {
            for (Path file : files) {
                if (!Files.isRegularFile(file)) {
                    continue;
                }
                String name = file.getFileName().toString();
                if (!DEATH_FILE_PATTERN.matcher(name).matches()) {
                    continue;
                }
                DeathRecord record = readDeathFile(file, level.registryAccess());
                if (record != null) {
                    deaths.add(record);
                }
            }
        } catch (IOException e) {
            LOGGER.error("Gagal membaca daftar kematian pemain {}", playerUuid, e);
        }
        deaths.sort(Comparator.comparingLong(DeathRecord::getTimestamp).reversed());
        return deaths;
    }

    public static List<UUID> listDeathIds(ServerLevel level, UUID playerUuid) {
        Path dir = getPlayerDeathsDir(level, playerUuid);
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        List<Path> matches = new ArrayList<>();
        try (DirectoryStream<Path> files = Files.newDirectoryStream(dir)) {
            for (Path file : files) {
                if (Files.isRegularFile(file)) {
                    String name = file.getFileName().toString();
                    if (DEATH_FILE_PATTERN.matcher(name).matches()) {
                        matches.add(file);
                    }
                }
            }
        } catch (IOException e) {
            return List.of();
        }
        matches.sort((a, b) -> {
            try {
                return Long.compare(Files.getLastModifiedTime(b).toMillis(), Files.getLastModifiedTime(a).toMillis());
            } catch (IOException ignored) {
                return 0;
            }
        });
        List<UUID> ids = new ArrayList<>(matches.size());
        for (Path p : matches) {
            String name = p.getFileName().toString();
            String uuidPart = name.substring(0, name.length() - 4);
            try {
                ids.add(UUID.fromString(uuidPart));
            } catch (IllegalArgumentException ignored) {
            }
        }
        return ids;
    }

    private static DeathRecord readDeathFile(Path file, HolderLookup.Provider lookup) {
        if (!Files.isRegularFile(file)) {
            return null;
        }
        try {
            CompoundTag compound = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
            RegistryOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, lookup);
            DataResult<DeathRecord> decoded = DeathRecord.CODEC.parse(ops, compound);
            return decoded.resultOrPartial(err ->
                LOGGER.error("Gagal men-decode file kematian {}: {}", file, err)
            ).orElse(null);
        } catch (IOException e) {
            LOGGER.error("Gagal membaca file kematian {}", file, e);
            return null;
        }
    }
}

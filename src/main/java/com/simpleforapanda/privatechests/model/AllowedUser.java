package com.simpleforapanda.privatechests.model;

import net.minecraft.nbt.CompoundTag;

import java.util.Locale;
import java.util.UUID;

/**
 * A name on a lock's sign, together with the accounts it has turned out to mean.
 *
 * <p>Names can change hands, so a name only counts until the first matching player
 * is seen. From then on that account has access, whatever it is called. A Java and a
 * Bedrock player may share an entry, so each platform has its own account.
 *
 * @param javaUuid    the Java account, or null while unknown
 * @param bedrockUuid the Bedrock account as Floodgate presents it, or null while unknown
 */
public record AllowedUser(String name, UUID javaUuid, UUID bedrockUuid) {

    public static AllowedUser unknown(String name) {
        return new AllowedUser(name, null, null);
    }

    public boolean allows(UUID uuid, String username, String floodgatePrefix) {
        UUID known = isBedrock(uuid) ? bedrockUuid : javaUuid;
        return known != null ? known.equals(uuid) : isNamed(username, floodgatePrefix);
    }

    /** Whether the entry reads like this player's name, ignoring case, Floodgate prefix and spaces versus underscores. */
    public boolean isNamed(String username, String floodgatePrefix) {
        return username != null && normalize(name, floodgatePrefix).equals(normalize(username, floodgatePrefix));
    }

    /** This entry tied to the player's account, if it names them and has no account for their platform yet. */
    public AllowedUser withPlayer(UUID uuid, String username, String floodgatePrefix) {
        if (isDerivedFromName(uuid) || !isNamed(username, floodgatePrefix)) {
            return this;
        }
        if (isBedrock(uuid)) {
            return bedrockUuid != null ? this : new AllowedUser(name, javaUuid, uuid);
        }
        return javaUuid != null ? this : new AllowedUser(name, uuid, bedrockUuid);
    }

    /** Floodgate puts the Xbox ID in the lower half of the UUID and leaves the upper half empty. */
    private static boolean isBedrock(UUID uuid) {
        return uuid.getMostSignificantBits() == 0;
    }

    /** Offline-mode UUIDs say no more than the name, and change when the server moves to online mode. */
    private static boolean isDerivedFromName(UUID uuid) {
        return uuid.version() == 3;
    }

    private static String normalize(String username, String floodgatePrefix) {
        String normalized = username.trim().toLowerCase(Locale.ROOT);

        if (floodgatePrefix != null && !floodgatePrefix.isEmpty() && normalized.startsWith(floodgatePrefix.toLowerCase(Locale.ROOT))) {
            normalized = normalized.substring(floodgatePrefix.length());
        }

        return normalized.replace('_', ' ');
    }

    CompoundTag toNbt() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Name", name);
        if (javaUuid != null) {
            tag.putString("JavaUuid", javaUuid.toString());
        }
        if (bedrockUuid != null) {
            tag.putString("BedrockUuid", bedrockUuid.toString());
        }
        return tag;
    }

    /** Entries saved before 1.7.0 only have a name. */
    static AllowedUser fromNbt(String name, CompoundTag tag) {
        return new AllowedUser(name, readUuid(tag, "JavaUuid"), readUuid(tag, "BedrockUuid"));
    }

    private static UUID readUuid(CompoundTag tag, String key) {
        try {
            return tag.getString(key).map(UUID::fromString).orElse(null);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }
}

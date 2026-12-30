package com.simpleforapanda.privatechests.model;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.Collections;
import java.util.HashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Represents a lock on a container group (chest, double chest, or barrel).
 * Stores ownership, access mode, allowed users, and positions of the container and sign.
 */
public class LockRecord {
    private final ResourceKey<Level> dimension;
    private final UUID ownerUuid;
    private final String ownerName;
    private final BlockPos signPos;
    private final Set<BlockPos> containerPositions;
    private final AccessMode accessMode;
    private final Set<AllowedUser> allowedUsers;
    private final long createdAt;
    private final long lastUpdatedAt;
    private final ContainerKind containerKind; // null on records saved before 1.6.1

    public LockRecord(
        ResourceKey<Level> dimension,
        UUID ownerUuid,
        String ownerName,
        BlockPos signPos,
        Set<BlockPos> containerPositions,
        AccessMode accessMode,
        Set<String> allowedUsers
    ) {
        this(dimension, ownerUuid, ownerName, signPos, containerPositions, accessMode, allowedUsers, System.currentTimeMillis(), System.currentTimeMillis());
    }

    public LockRecord(
        ResourceKey<Level> dimension,
        UUID ownerUuid,
        String ownerName,
        BlockPos signPos,
        Set<BlockPos> containerPositions,
        AccessMode accessMode,
        Set<String> allowedUsers,
        long createdAt,
        long lastUpdatedAt
    ) {
        this(dimension, ownerUuid, ownerName, signPos, containerPositions, accessMode,
            allowedUsers.stream().map(AllowedUser::unknown).collect(Collectors.toSet()), createdAt, lastUpdatedAt, null);
    }

    private LockRecord(
        ResourceKey<Level> dimension,
        UUID ownerUuid,
        String ownerName,
        BlockPos signPos,
        Set<BlockPos> containerPositions,
        AccessMode accessMode,
        Set<AllowedUser> allowedUsers,
        long createdAt,
        long lastUpdatedAt,
        ContainerKind containerKind
    ) {
        this.dimension = dimension;
        this.ownerUuid = ownerUuid;
        this.ownerName = ownerName;
        this.signPos = signPos;
        this.containerPositions = new HashSet<>(containerPositions);
        this.accessMode = accessMode;
        this.allowedUsers = new HashSet<>(allowedUsers);
        this.createdAt = createdAt;
        this.lastUpdatedAt = lastUpdatedAt;
        this.containerKind = containerKind;
    }

    /**
     * What the sign says now. Names that were already on it keep the accounts they are
     * tied to, and players added by command keep their access.
     */
    public LockRecord withAccess(AccessMode newMode, Set<String> namesOnSign) {
        Set<AllowedUser> newAllowedUsers = allowedUsers.stream()
            .filter(AllowedUser::addedByCommand)
            .collect(Collectors.toCollection(HashSet::new));
        for (String name : namesOnSign) {
            newAllowedUsers.add(allowedUsers.stream()
                .filter(user -> !user.addedByCommand() && user.name().equalsIgnoreCase(name))
                .findFirst()
                .map(user -> new AllowedUser(name, user.javaUuid(), user.bedrockUuid(), false))
                .orElseGet(() -> AllowedUser.unknown(name)));
        }
        return withAllowedUsers(newMode, newAllowedUsers);
    }

    /** Gives a player access without a place on the sign. */
    public LockRecord withPlayerAdded(String name) {
        Set<AllowedUser> newAllowedUsers = new HashSet<>(allowedUsers);
        newAllowedUsers.add(AllowedUser.byCommand(name));
        return withAllowedUsers(accessMode, newAllowedUsers);
    }

    /**
     * Undoes {@link #withPlayerAdded}; names on the sign stay.
     *
     * @return this same record if no such player was added by command
     */
    public LockRecord withPlayerRemoved(String username, String floodgatePrefix) {
        Set<AllowedUser> newAllowedUsers = new HashSet<>(allowedUsers);
        return newAllowedUsers.removeIf(user -> user.addedByCommand() && user.isNamed(username, floodgatePrefix))
            ? withAllowedUsers(accessMode, newAllowedUsers)
            : this;
    }

    private LockRecord withAllowedUsers(AccessMode newMode, Set<AllowedUser> newAllowedUsers) {
        return new LockRecord(dimension, ownerUuid, ownerName, signPos, containerPositions, newMode, newAllowedUsers, createdAt, System.currentTimeMillis(), containerKind);
    }

    /**
     * Ties the names that match this player to their account. Not a change of who has
     * access, so this does not count as an update of the lock.
     *
     * @return this same record if there was nothing to tie
     */
    public LockRecord withKnownPlayer(UUID uuid, String username, String floodgatePrefix) {
        Set<AllowedUser> known = allowedUsers.stream()
            .map(user -> user.withPlayer(uuid, username, floodgatePrefix))
            .collect(Collectors.toSet());
        return known.equals(allowedUsers)
            ? this
            : new LockRecord(dimension, ownerUuid, ownerName, signPos, containerPositions, accessMode, known, createdAt, lastUpdatedAt, containerKind);
    }

    public LockRecord withOwner(UUID newOwnerUuid, String newOwnerName) {
        return new LockRecord(dimension, newOwnerUuid, newOwnerName, signPos, containerPositions, accessMode, allowedUsers, createdAt, System.currentTimeMillis(), containerKind);
    }

    public LockRecord withContainerPositions(Set<BlockPos> newPositions) {
        return new LockRecord(dimension, ownerUuid, ownerName, signPos, newPositions, accessMode, allowedUsers, createdAt, System.currentTimeMillis(), containerKind);
    }

    /** Descriptive only, so unlike the other changes this does not count as an update of the lock. */
    public LockRecord withContainerKind(ContainerKind newKind) {
        return new LockRecord(dimension, ownerUuid, ownerName, signPos, containerPositions, accessMode, allowedUsers, createdAt, lastUpdatedAt, newKind);
    }

    public ResourceKey<Level> getDimension() {
        return dimension;
    }

    public UUID getOwnerUuid() {
        return ownerUuid;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public BlockPos getSignPos() {
        return signPos;
    }

    public Set<BlockPos> getContainerPositions() {
        return Collections.unmodifiableSet(containerPositions);
    }

    public AccessMode getAccessMode() {
        return accessMode;
    }

    /** The names of everyone who was given access, on the sign or by command. */
    public Set<String> getAllowedUsers() {
        return allowedUsers.stream().map(AllowedUser::name).collect(Collectors.toUnmodifiableSet());
    }

    /** The listed names, as written on the sign. */
    public Set<String> getNamesOnSign() {
        return getNames(false);
    }

    public Set<String> getNamesAddedByCommand() {
        return getNames(true);
    }

    private Set<String> getNames(boolean addedByCommand) {
        return allowedUsers.stream()
            .filter(user -> user.addedByCommand() == addedByCommand)
            .map(AllowedUser::name)
            .collect(Collectors.toUnmodifiableSet());
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public long getLastUpdatedAt() {
        return lastUpdatedAt;
    }

    /** Empty for locks saved before 1.6.1 whose container has not been visited since. */
    public Optional<ContainerKind> getContainerKind() {
        return Optional.ofNullable(containerKind);
    }

    /** Whether this player was given access, by account where it is known and by name otherwise. */
    public boolean isUserAllowed(UUID uuid, String username, String floodgatePrefix) {
        return allowedUsers.stream().anyMatch(user -> user.allows(uuid, username, floodgatePrefix));
    }

    /** Whether this name was given access, no matter which account it belongs to. */
    public boolean isNameListed(String username, String floodgatePrefix) {
        return allowedUsers.stream().anyMatch(user -> user.isNamed(username, floodgatePrefix));
    }

    public CompoundTag toNbt() {
        CompoundTag tag = new CompoundTag();

        tag.putString("Dimension", dimension.identifier().toString());
        tag.putLong("OwnerMost", ownerUuid.getMostSignificantBits());
        tag.putLong("OwnerLeast", ownerUuid.getLeastSignificantBits());
        tag.putString("OwnerName", ownerName);
        tag.putInt("SignPosX", signPos.getX());
        tag.putInt("SignPosY", signPos.getY());
        tag.putInt("SignPosZ", signPos.getZ());
        tag.putString("AccessMode", accessMode.name());

        ListTag containerList = new ListTag();
        for (BlockPos pos : containerPositions) {
            CompoundTag posTag = new CompoundTag();
            posTag.putInt("X", pos.getX());
            posTag.putInt("Y", pos.getY());
            posTag.putInt("Z", pos.getZ());
            containerList.add(posTag);
        }
        tag.put("Containers", containerList);

        ListTag userList = new ListTag();
        for (AllowedUser user : allowedUsers) {
            userList.add(user.toNbt());
        }
        tag.put("AllowedUsers", userList);

        tag.putLong("CreatedAt", createdAt);
        tag.putLong("LastUpdatedAt", lastUpdatedAt);
        if (containerKind != null) {
            tag.putString("ContainerKind", containerKind.name());
        }

        return tag;
    }

    public static LockRecord fromNbt(CompoundTag tag) {
        // Records saved before dimension support were only reachable in the overworld
        ResourceKey<Level> dimension = tag.getString("Dimension")
            .map(Identifier::tryParse)
            .map(id -> ResourceKey.create(Registries.DIMENSION, id))
            .orElse(Level.OVERWORLD);
        UUID ownerUuid = new UUID(
            tag.getLong("OwnerMost").orElse(0L),
            tag.getLong("OwnerLeast").orElse(0L)
        );
        String ownerName = tag.getString("OwnerName").orElse("Unknown");
        BlockPos signPos = new BlockPos(
            tag.getInt("SignPosX").orElse(0),
            tag.getInt("SignPosY").orElse(0),
            tag.getInt("SignPosZ").orElse(0)
        );

        AccessMode accessMode = tag.getString("AccessMode")
            .map(value -> {
                try {
                    return AccessMode.valueOf(value);
                } catch (IllegalArgumentException ignored) {
                    return AccessMode.PRIVATE;
                }
            })
            .orElse(AccessMode.PRIVATE);

        Set<BlockPos> containerPositions = new HashSet<>();
        tag.getList("Containers").ifPresent(containerList -> {
            for (int i = 0; i < containerList.size(); i++) {
                containerList.getCompound(i).ifPresent(posTag -> {
                    containerPositions.add(new BlockPos(
                        posTag.getInt("X").orElse(0),
                        posTag.getInt("Y").orElse(0),
                        posTag.getInt("Z").orElse(0)
                    ));
                });
            }
        });

        Set<AllowedUser> allowedUsers = new HashSet<>();
        tag.getList("AllowedUsers").ifPresent(userList -> {
            for (int i = 0; i < userList.size(); i++) {
                userList.getCompound(i).ifPresent(userTag -> userTag.getString("Name")
                    .ifPresent(name -> allowedUsers.add(AllowedUser.fromNbt(name, userTag))));
            }
        });

        long createdAt = tag.getLong("CreatedAt").orElse(0L);
        long lastUpdatedAt = tag.getLong("LastUpdatedAt").orElse(0L);

        ContainerKind containerKind = tag.getString("ContainerKind").flatMap(ContainerKind::fromSavedName).orElse(null);

        return new LockRecord(dimension, ownerUuid, ownerName, signPos, containerPositions, accessMode, allowedUsers, createdAt, lastUpdatedAt, containerKind);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof LockRecord that)) return false;
        return Objects.equals(dimension, that.dimension)
            && Objects.equals(ownerUuid, that.ownerUuid)
            && Objects.equals(signPos, that.signPos)
            && Objects.equals(containerPositions, that.containerPositions)
            && accessMode == that.accessMode
            && Objects.equals(allowedUsers, that.allowedUsers);
    }

    @Override
    public int hashCode() {
        return Objects.hash(dimension, ownerUuid, signPos, containerPositions, accessMode, allowedUsers);
    }

    @Override
    public String toString() {
        return "LockRecord{"
            + "dimension=" + dimension.identifier()
            + ", ownerUuid=" + ownerUuid
            + ", signPos=" + signPos
            + ", containerPositions=" + containerPositions
            + ", accessMode=" + accessMode
            + ", allowedUsers=" + allowedUsers
            + '}';
    }
}

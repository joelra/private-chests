package com.simpleforapanda.privatechests.model;

import java.util.Optional;

/**
 * The kind of container a lock protects. Saved with the lock so that commands can
 * name a container without loading its chunk.
 */
public enum ContainerKind {
    CHEST("Chest"),
    BARREL("Barrel");

    private final String displayName;

    ContainerKind(String displayName) {
        this.displayName = displayName;
    }

    public String displayName(int blockCount) {
        return this == CHEST && blockCount > 1 ? "Double Chest" : displayName;
    }

    static Optional<ContainerKind> fromSavedName(String name) {
        for (ContainerKind kind : values()) {
            if (kind.name().equals(name)) {
                return Optional.of(kind);
            }
        }
        return Optional.empty();
    }
}

package com.analista.mzsublimaciones.Storage;

public enum StorageVisibility {
    PUBLIC("public"),
    PRIVATE("private");

    private final String prefix;

    StorageVisibility(String prefix) {
        this.prefix = prefix;
    }

    public String getPrefix() {
        return prefix;
    }
}

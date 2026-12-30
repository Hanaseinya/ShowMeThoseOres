package com.showmethoseores.config;

import net.minecraft.network.chat.Component;

public enum OutlineMode {
    OFF("off"),
    ON("on");

    private final String key;

    OutlineMode(String key) {
        this.key = key;
    }

    public Component displayName() {
        return Component.translatable("showmethoseores.outline_mode." + this.key);
    }
}

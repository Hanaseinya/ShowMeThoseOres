package com.showmethoseores.config;

import net.minecraft.network.chat.Component;

public enum OutlineColor {
    GOLD("gold", 0xFFFFC857),
    CYAN("cyan", 0xFF58D6FF),
    GREEN("green", 0xFF7CF29C),
    RED("red", 0xFFFF6B6B),
    WHITE("white", 0xFFF4F7FB);

    private final String key;
    private final int argb;

    OutlineColor(String key, int argb) {
        this.key = key;
        this.argb = argb;
    }

    public int argb() {
        return this.argb;
    }

    public Component displayName() {
        return Component.translatable("showmethoseores.outline_color." + this.key);
    }
}

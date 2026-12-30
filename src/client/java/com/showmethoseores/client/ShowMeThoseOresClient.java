package com.showmethoseores.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.showmethoseores.client.render.TargetBlockIndex;
import com.showmethoseores.client.render.TargetBlockRenderer;
import com.showmethoseores.config.ShowMeThoseOresConfig;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.MipmapStrategy;
import net.minecraft.client.renderer.texture.ReloadableTexture;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.metadata.texture.TextureMetadataSection;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.IOException;
import java.io.InputStream;

public final class ShowMeThoseOresClient implements ClientModInitializer {
    public static final String MOD_ID = "showmethoseores";
    public static final Identifier ICON_ID = Identifier.fromNamespaceAndPath(MOD_ID, "textures/gui/icon.png");

    @Override
    public void onInitializeClient() {
        ShowMeThoseOresConfig.load();


        ClientLifecycleEvents.CLIENT_STARTED.register(client -> registerIcon());

        ClientChunkEvents.CHUNK_LOAD.register(TargetBlockIndex::onChunkLoad);
        ClientChunkEvents.CHUNK_UNLOAD.register(TargetBlockIndex::onChunkUnload);
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, level) -> TargetBlockIndex.reset());
        LevelRenderEvents.COLLECT_SUBMITS.register(TargetBlockRenderer::onCollectSubmits);
    }

    private static void registerIcon() {
        TextureManager textureManager = Minecraft.getInstance().getTextureManager();
        textureManager.registerAndLoad(ICON_ID, new ReloadableTexture(ICON_ID) {
            @Override
            public TextureContents loadContents(ResourceManager resourceManager) throws IOException {
                InputStream stream = ShowMeThoseOresClient.class.getResourceAsStream(
                        "/assets/showmethoseores/textures/gui/icon.png");
                if (stream == null) {
                    return TextureContents.createMissing();
                }

                try (InputStream input = stream) {
                    NativeImage image = NativeImage.read(input);
                    TextureMetadataSection metadata = new TextureMetadataSection(
                            false, false, MipmapStrategy.AUTO, 0.1F);
                    return new TextureContents(image, metadata);
                }
            }
        });
    }
}

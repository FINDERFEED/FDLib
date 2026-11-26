package com.finderfeed.fdlib.util.client;

import com.finderfeed.fdlib.FDLib;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL11;

@EventBusSubscriber(modid = FDLib.MOD_ID, value = Dist.CLIENT)
public class FDLevelDepthBufferExtractor {

    private static RenderTarget depthBuffer;
    private static int width;
    private static int height;
    private static boolean requested;

    private static void resizeDepthBufferIfNeeded(){
        Minecraft minecraft = Minecraft.getInstance();
        int windowWidth = minecraft.getWindow().getWidth();
        int windowHeight = minecraft.getWindow().getHeight();

        if (depthBuffer == null){
            depthBuffer = new TextureTarget(windowWidth, windowHeight, true, Minecraft.ON_OSX);

        }else if (width != windowWidth || height != windowHeight){
            depthBuffer.resize(windowWidth, windowHeight, Minecraft.ON_OSX);
        }else{
            return;
        }
        width = windowWidth;
        height = windowHeight;
        minecraft.getMainRenderTarget().bindWrite(false);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void captureDepthBuffer(RenderLevelStageEvent event){
        if (!requested) return;
        boolean fabulous = Minecraft.useShaderTransparency();

        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL && (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER || !fabulous)) return;

        Minecraft minecraft = Minecraft.getInstance();
        RenderTarget main = minecraft.getMainRenderTarget();
        resizeDepthBufferIfNeeded();

        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_WEATHER){
            depthBuffer.copyDepthFrom(main);
            main.bindWrite(false);
        }else{

            if (!fabulous){
                depthBuffer.copyDepthFrom(main);
            }
            depthBuffer.bindWrite(false);

            RenderSystem.depthMask(true);
            RenderSystem.depthFunc(GL11.GL_ALWAYS);

            double[] depthRange = new double[2];
            GL11.glGetDoublev(GL11.GL_DEPTH_RANGE, depthRange);
            GL11.glDepthRange(0, 0);

            minecraft.gameRenderer.renderItemInHand(event.getCamera(), event.getPartialTick().getGameTimeDeltaPartialTick(true), event.getModelViewMatrix());
            main.bindWrite(false);

            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            GL11.glDepthRange(depthRange[0], depthRange[1]);

        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void finishFrame(RenderFrameEvent.Post event){
        requested = false;
    }

    @SubscribeEvent
    public static void onLogoff(ClientPlayerNetworkEvent.LoggingOut event){
        requested = false;
        if (depthBuffer != null){
            depthBuffer.destroyBuffers();
            depthBuffer = null;
            width = 0;
            height = 0;
        }
    }

    @Nullable
    public static RenderTarget getDepthBuffer(){
        return depthBuffer;
    }

    public static void requestDepthBuffer(){
        requested = true;
    }

}

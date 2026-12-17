package com.custom.gravestone.client.render;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;

/**
 * RenderState untuk {@link GravestoneBlockEntityRenderer} pada arsitektur render Minecraft 26.3.
 */
public class GravestoneBlockEntityRenderState extends BlockEntityRenderState {
    public Component graveName;
    public Direction facing = Direction.NORTH;
    public int textColorArgb = 0xFFFFFFFF;
    public boolean renderSkull = false;
    public RenderType skullRenderType;
}

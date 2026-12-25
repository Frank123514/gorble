package net.got.event.entity.client.projectile;

import net.got.event.entity.projectile.MetalArrowEntity;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.ArrowRenderState;
import net.minecraft.resources.Identifier;

public class MetalArrowRenderer extends ArrowRenderer<MetalArrowEntity, ArrowRenderState> {

    private final Identifier texture;

    public MetalArrowRenderer(EntityRendererProvider.Context ctx, String metal) {
        super(ctx);
        this.texture = Identifier.fromNamespaceAndPath("got", "textures/entity/projectile/" + metal + "_arrow.png");
    }

    @Override
    protected Identifier getTextureLocation(ArrowRenderState state) { return texture; }

    @Override
    public ArrowRenderState createRenderState() { return new ArrowRenderState(); }
}

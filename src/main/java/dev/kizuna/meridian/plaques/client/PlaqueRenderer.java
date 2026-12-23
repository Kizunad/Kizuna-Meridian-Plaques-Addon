package dev.kizuna.meridian.plaques.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.kizuna.meridian.plaques.Inscription;
import dev.kizuna.meridian.plaques.PlaqueBlock;
import dev.kizuna.meridian.plaques.PlaqueBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** 只画字；木头部分是普通方块模型。 */
final class PlaqueRenderer implements BlockEntityRenderer<PlaqueBlockEntity, PlaqueRenderer.State> {
    private static final int VIEW_DISTANCE = 96;
    private static final float HALF = 0.5F;

    static final class State extends BlockEntityRenderState {
        private Inscription inscription;
        private TextFaces.Face face;
        private Direction facing;
        private boolean column;
        private boolean old;
        private int level;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(PlaqueBlockEntity plaque, State state, float partialTick, Vec3 camera,
            ModelFeatureRenderer.CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(plaque, state, partialTick, camera, breaking);
        var blockState = plaque.getBlockState();
        var block = (PlaqueBlock) blockState.getBlock();
        state.inscription = plaque.inscription();
        state.face = TextFaces.get(block.faceKey(blockState));
        state.facing = blockState.getValue(PlaqueBlock.FACING);
        state.column = block.column();
        state.old = blockState.getValue(PlaqueBlock.OLD);
        state.level = level(camera.distanceTo(Vec3.atCenterOf(plaque.getBlockPos())));
    }

    /** 挑和屏幕上大小最接近、又不比屏幕糊的那一级。 */
    private static int level(double distance) {
        var client = Minecraft.getInstance();
        double halfView = Math.tan(Math.toRadians(client.options.fov().get()) / 2);
        double onScreen = client.getWindow().getHeight() / (2 * halfView * Math.max(distance, 1));
        return (int) Math.floor(Math.log(PlaqueTextures.PIXELS_PER_BLOCK / onScreen) / Math.log(2));
    }

    @Override
    public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.face == null) {
            return;
        }
        Identifier texture = PlaqueTextures.get(state.inscription, state.face.width(), state.face.height(),
                state.column, state.old, state.level);
        if (texture == null) {
            return;
        }
        TextFaces.Face face = state.face;
        int light = state.lightCoords;
        poses.pushPose();
        poses.translate(HALF, HALF, HALF);
        poses.mulPose(Axis.YP.rotationDegrees(Direction.NORTH.toYRot() - state.facing.toYRot()));
        poses.translate(-HALF, -HALF, -HALF);
        collector.submitCustomGeometry(poses, RenderTypes.textPolygonOffset(texture), (pose, vertices) -> {
            vertex(pose, vertices, face.topLeft(), 0, 0, light);
            vertex(pose, vertices, face.bottomLeft(), 0, 1, light);
            vertex(pose, vertices, face.bottomRight(), 1, 1, light);
            vertex(pose, vertices, face.topRight(), 1, 0, light);
        });
        poses.popPose();
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer vertices, Vector3f point, float u, float v,
            int light) {
        vertices.addVertex(pose, point).setColor(-1).setUv(u, v).setLight(light);
    }

    /** 宽匾比自己那格大得多，那格出了画面字也还得在。 */
    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }
}

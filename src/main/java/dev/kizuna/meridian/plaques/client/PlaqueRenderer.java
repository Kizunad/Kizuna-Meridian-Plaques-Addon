package dev.kizuna.meridian.plaques.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.kizuna.meridian.plaques.InkColor;
import dev.kizuna.meridian.plaques.Inscription;
import dev.kizuna.meridian.plaques.PlaqueBlock;
import dev.kizuna.meridian.plaques.PlaqueBlockEntity;
import dev.kizuna.meridian.plaques.text.TextFlow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** 画字，和酒旗那块会摆的布；其余是普通方块模型。 */
final class PlaqueRenderer implements BlockEntityRenderer<PlaqueBlockEntity, PlaqueRenderer.State> {
    private static final int VIEW_DISTANCE = 96;
    private static final float HALF = 0.5F;
    /** 摆一个来回的刻数。 */
    private static final int SWAY_TICKS = 70;
    private static final float SWAY = 0.07F;
    private static final float THICKNESS = 0.0125F;
    private static final int FOLDS = 8;
    private static final float CLOTH_LENGTH = 1.6F;
    /** 正好在折上时别因为舍入原地打转。 */
    private static final float FOLD_SLACK = 1e-3F;
    /** 离得比这远，布只折两段。 */
    private static final double PLAIN_FROM = 40;

    static final class State extends BlockEntityRenderState {
        private Inscription inscription;
        private TextFaces.Sides sides;
        private Direction facing;
        private TextFlow flow;
        private int rgb;
        private int bodyRgb;
        private int level;
        private float sway;
        private int folds;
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
        state.sides = TextFaces.get(block.faceKey(blockState));
        state.facing = blockState.getValue(PlaqueBlock.FACING);
        state.flow = block.flow();
        boolean old = blockState.getValue(PlaqueBlock.OLD);
        state.rgb = block.rgb(state.inscription.color(), old);
        state.bodyRgb = block.rgb(InkColor.INK, old);
        double distance = camera.distanceTo(Vec3.atCenterOf(plaque.getBlockPos()));
        state.level = level(distance);
        state.folds = distance > PLAIN_FROM ? 2 : FOLDS;
        // 每面旗错开一点，整条街不一齐摆；按一个整周期取余，走久了也不跳。
        state.sway = (Math.floorMod(plaque.getLevel().getGameTime(), SWAY_TICKS) + partialTick) * Mth.TWO_PI / SWAY_TICKS
                + Math.floorMod(plaque.getBlockPos().asLong() * 31, 64) * Mth.TWO_PI / 64;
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
        TextFaces.Sides sides = state.sides;
        if (sides == null) {
            return;
        }
        poses.pushPose();
        poses.translate(HALF, HALF, HALF);
        poses.mulPose(Axis.YP.rotationDegrees(Direction.NORTH.toYRot() - state.facing.toYRot()));
        poses.translate(-HALF, -HALF, -HALF);
        cloth(state, poses, collector);
        write(state, sides.front(), state.flow, poses, collector);
        write(state, sides.back(), state.flow, poses, collector);
        write(state, sides.body(), TextFlow.BODY, poses, collector);
        poses.popPose();
    }

    /** 写在布上的字切成几段跟着布弯；硬面上一整张。 */
    private static void write(State state, TextFaces.Face face, TextFlow flow, PoseStack poses,
            SubmitNodeCollector collector) {
        if (face == null) {
            return;
        }
        PlaqueSheets.Strip strip = PlaqueTextures.get(state.inscription, face.width(), face.height(), flow,
                flow == TextFlow.BODY ? state.bodyRgb : state.rgb, state.level);
        if (strip == null) {
            return;
        }
        int light = state.lightCoords;
        boolean onCloth = !state.sides.cloth().isEmpty();
        collector.submitCustomGeometry(poses, RenderTypes.textPolygonOffset(strip.texture()), (pose, vertices) -> {
            float high = face.topLeft().y;
            float low = face.bottomLeft().y;
            for (float from = high; from > low;) {
                float to = onCloth ? nextFold(state, from, low) : low;
                float top = (high - from) / (high - low);
                float bottom = (high - to) / (high - low);
                from = to;
                letter(state, pose, vertices, face.topLeft(), face.bottomLeft(), 0, top, strip, onCloth, light);
                letter(state, pose, vertices, face.topLeft(), face.bottomLeft(), 0, bottom, strip, onCloth, light);
                letter(state, pose, vertices, face.topRight(), face.bottomRight(), 1, bottom, strip, onCloth, light);
                letter(state, pose, vertices, face.topRight(), face.bottomRight(), 1, top, strip, onCloth, light);
            }
        });
    }

    private static void letter(State state, PoseStack.Pose pose, VertexConsumer vertices, Vector3f top,
            Vector3f bottom, float u, float v, PlaqueSheets.Strip strip, boolean onCloth, int light) {
        float y = Mth.lerp(v, top.y, bottom.y);
        float z = Mth.lerp(v, top.z, bottom.z);
        float x = Mth.lerp(v, top.x, bottom.x) + (onCloth ? drift(state, y, z) : 0);
        vertices.addVertex(pose, x, y, z).setColor(-1).setUv(strip.u(u), strip.v(v)).setLight(light);
    }

    private static void cloth(State state, PoseStack poses, SubmitNodeCollector collector) {
        for (TextFaces.Strip strip : state.sides.cloth()) {
            collector.submitCustomGeometry(poses, RenderTypes.entityCutoutCull(strip.texture()), (pose, vertices) -> {
                for (float top = strip.top(), bottom; top > strip.bottom(); top = bottom) {
                    bottom = nextFold(state, top, strip.bottom());
                    for (int side = -1; side <= 1; side += 2) {
                        // 从 x 小的一面看，z 小的在左手；另一面反过来，两面都朝外。
                        float near = side < 0 ? strip.front() : strip.back();
                        float far = side < 0 ? strip.back() : strip.front();
                        thread(state, pose, vertices, strip, near, top, side);
                        thread(state, pose, vertices, strip, near, bottom, side);
                        thread(state, pose, vertices, strip, far, bottom, side);
                        thread(state, pose, vertices, strip, far, top, side);
                    }
                }
            });
        }
    }

    /** 从 y 往下的下一道折。布的各块和字都在同一组高度上折，接缝不裂，字也不会陷进布里。 */
    private static float nextFold(State state, float y, float bottom) {
        float top = state.sides.clothTop();
        float height = CLOTH_LENGTH / state.folds;
        float next = top - ((float) Math.floor((top - y) / height + FOLD_SLACK) + 1) * height;
        return Math.max(next, bottom);
    }

    private static void thread(State state, PoseStack.Pose pose, VertexConsumer vertices, TextFaces.Strip strip,
            float z, float y, int side) {
        // 贴图一格 32 像素，布上一格也铺 32 像素；长布比一格长，v 按整块压进一张。
        float u = Mth.clamp(z - strip.front(), 0, 1);
        float v = Math.min(1, strip.top() - strip.bottom());
        vertices.addVertex(pose, HALF + side * THICKNESS + drift(state, y, z), y, z).setColor(-1)
                .setUv(u, v * (strip.top() - y) / (strip.top() - strip.bottom()))
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(state.lightCoords).setNormal(pose, side, 0, 0);
    }

    /** 布离开原位多远：顶上系着不动，越往下摆得越开，波纹从上往下走，外沿比靠墙一侧慢半拍。 */
    private static float drift(State state, float y, float z) {
        float down = Math.max(0, state.sides.clothTop() - y);
        return SWAY * (float) Math.pow(down, 1.4) * (Mth.sin(state.sway - down * 1.9F + z * 1.3F)
                + 0.35F * Mth.sin(state.sway * 3 - down * 4.2F - z * 2.1F));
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

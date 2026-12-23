package dev.kizuna.meridian.plaques.client;

import dev.kizuna.meridian.plaques.InkColor;
import dev.kizuna.meridian.plaques.Inscription;
import dev.kizuna.meridian.plaques.PlaqueBlock;
import dev.kizuna.meridian.plaques.PlaqueBlockEntity;
import dev.kizuna.meridian.plaques.PlaqueNetworking;
import dev.kizuna.meridian.plaques.ReadingDirection;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;

/** 写匾：上面是样子，下面是字、落款、字体、字色、排向、字号、尺寸、新旧。 */
final class PlaqueEditScreen extends Screen {
    private static final int COLUMN = 150;
    private static final int GAP = 8;
    private static final int ROW = 24;
    private static final int WIDGET = 20;
    private static final int LABEL = 11;
    private static final int TOP = 14;
    private static final int PREVIEW_HEIGHT = 74;
    private static final int PREVIEW_PADDING = 6;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GREY = 0xFFA0A0A0;
    private static final int FRAME = 0xFF707070;
    private static final List<Integer> SCALES = List.of(100, 80, 60);
    private static final int DARK_GROUND = 0xFF15110F;
    private static final int RED_GROUND = 0xFF6A1712;
    private static final int WOOD_GROUND = 0xFF765433;

    private final BlockPos pos;
    private final PlaqueBlock block;
    private Inscription draft;
    private int size;
    private boolean old;
    private final List<Integer> sizes;
    private EditBox text;
    private EditBox signature;

    PlaqueEditScreen(PlaqueBlockEntity plaque) {
        super(Component.translatable("screen.meridian_plaques.title"));
        BlockState state = plaque.getBlockState();
        pos = plaque.getBlockPos();
        block = (PlaqueBlock) state.getBlock();
        draft = plaque.inscription();
        size = block.size(state);
        old = state.getValue(PlaqueBlock.OLD);
        var level = plaque.getLevel();
        sizes = block.sizes().stream()
                .filter(each -> each == size || block.hasRoom(level, pos, block.withSize(state, each))).toList();
    }

    @Override
    protected void init() {
        int left = width / 2 - COLUMN - GAP / 2;
        int right = width / 2 + GAP / 2;
        int y = TOP + PREVIEW_HEIGHT + GAP + LABEL;
        text = box(left, y, block.canSign() ? COLUMN : COLUMN * 2 + GAP, "text", draft.text(), block.maxCharacters());
        if (block.canSign()) {
            signature = box(right, y, COLUMN, "signature", draft.signature(), Inscription.MAX_SIGNATURE);
        }
        y += ROW + 2;
        List<AbstractWidget> choices = new ArrayList<>();
        List<Identifier> fonts = new ArrayList<>(PlaqueFonts.listed());
        if (!fonts.contains(draft.font())) {
            fonts.add(draft.font());
        }
        choices.add(CycleButton.builder(PlaqueFonts::name, draft.font()).withValues(fonts)
                .create(0, 0, COLUMN, WIDGET, label("font"), (button, value) -> draft = new Inscription(draft.text(),
                        draft.signature(), value, draft.color(), draft.direction(), draft.scale())));
        choices.add(CycleButton.builder((InkColor value) -> Component.translatable(value.translationKey()),
                        draft.color()).withValues(InkColor.values())
                .create(0, 0, COLUMN, WIDGET, label("color"), (button, value) -> draft = new Inscription(draft.text(),
                        draft.signature(), draft.font(), value, draft.direction(), draft.scale())));
        if (!block.column()) {
            choices.add(CycleButton.builder((ReadingDirection value) -> Component.translatable(value.translationKey()),
                            draft.direction()).withValues(ReadingDirection.values())
                    .create(0, 0, COLUMN, WIDGET, label("direction"), (button, value) -> draft = new Inscription(
                            draft.text(), draft.signature(), draft.font(), draft.color(), value, draft.scale())));
        }
        List<Integer> scales = new ArrayList<>(SCALES);
        if (!scales.contains(draft.scale())) {
            scales.add(draft.scale());
        }
        choices.add(CycleButton.builder((Integer value) -> Component.literal(value + "%"), (Integer) draft.scale())
                .withValues(scales)
                .create(0, 0, COLUMN, WIDGET, label("scale"), (button, value) -> draft = new Inscription(draft.text(),
                        draft.signature(), draft.font(), draft.color(), draft.direction(), value)));
        if (block.sizes().size() > 1) {
            choices.add(CycleButton.builder((Integer value) -> Component.translatable(
                            "screen.meridian_plaques.blocks", value), (Integer) size).withValues(sizes)
                    .create(0, 0, COLUMN, WIDGET, label(block.column() ? "height" : "width"),
                            (button, value) -> size = value));
        }
        choices.add(CycleButton.booleanBuilder(Component.translatable("screen.meridian_plaques.old"),
                        Component.translatable("screen.meridian_plaques.new"), old)
                .create(0, 0, COLUMN, WIDGET, label("finish"), (button, value) -> old = value));
        for (int index = 0; index < choices.size(); index++) {
            AbstractWidget choice = choices.get(index);
            choice.setPosition(index % 2 == 0 ? left : right, y + index / 2 * ROW);
            addRenderableWidget(choice);
        }
        y += (choices.size() + 1) / 2 * ROW + 4;
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> save())
                .bounds(left, y, COLUMN, WIDGET).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> onClose())
                .bounds(right, y, COLUMN, WIDGET).build());
    }

    private static Component label(String name) {
        return Component.translatable("screen.meridian_plaques." + name);
    }

    private EditBox box(int x, int y, int boxWidth, String name, String value, int characters) {
        var box = new EditBox(font, x, y, boxWidth, WIDGET, label(name));
        // 一个生僻字占两个 char；真正的字数在 changed 里按字截。
        box.setMaxLength(characters * 2);
        box.setValue(value);
        box.setResponder(ignored -> changed());
        addRenderableWidget(box);
        return box;
    }

    private void changed() {
        draft = new Inscription(text.getValue(), signature == null ? "" : signature.getValue(), draft.font(),
                draft.color(), draft.direction(), draft.scale()).limitedTo(block.maxCharacters(), block.canSign());
    }

    @Override
    protected void setInitialFocus() {
        setInitialFocus(text);
    }

    private void save() {
        ClientPlayNetworking.send(new PlaqueNetworking.Write(pos, draft, size, old));
        onClose();
    }

    @Override
    public void tick() {
        // 匾没了或者走远了就关掉。
        if (!(minecraft.level.getBlockEntity(pos) instanceof PlaqueBlockEntity)
                || !minecraft.player.isWithinBlockInteractionRange(pos, 4)) {
            onClose();
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        preview(graphics);
        graphics.text(font, Component.translatable("screen.meridian_plaques.text_limit", block.maxCharacters()),
                text.getX(), text.getY() - LABEL, GREY);
        if (signature != null) {
            graphics.text(font, label("signature"), signature.getX(), signature.getY() - LABEL, GREY);
        }
    }

    private void preview(GuiGraphicsExtractor graphics) {
        BlockState state = block.withSize(block.defaultBlockState().setValue(PlaqueBlock.OLD, old), size);
        TextFaces.Face face = TextFaces.get(block.faceKey(state));
        if (face == null) {
            return;
        }
        float pixels = Math.min((PREVIEW_HEIGHT - 2F * PREVIEW_PADDING) / face.height(),
                (COLUMN * 2F + GAP - 2 * PREVIEW_PADDING) / face.width());
        int wide = Math.round(face.width() * pixels);
        int high = Math.round(face.height() * pixels);
        int x = (width - wide) / 2;
        int y = TOP + (PREVIEW_HEIGHT - high) / 2;
        graphics.fill(x - PREVIEW_PADDING, y - PREVIEW_PADDING, x + wide + PREVIEW_PADDING,
                y + high + PREVIEW_PADDING, FRAME);
        graphics.fill(x - PREVIEW_PADDING + 1, y - PREVIEW_PADDING + 1, x + wide + PREVIEW_PADDING - 1,
                y + high + PREVIEW_PADDING - 1, ground());
        Identifier texture = PlaqueTextures.get(draft, face.width(), face.height(), block.column(), old, 0);
        if (texture == null) {
            graphics.text(font, label("blank"), (width - font.width(label("blank"))) / 2, y + high / 2 - 4, WHITE);
        } else {
            graphics.blit(texture, x, y, x + wide, y + high, 0, 1, 0, 1);
        }
    }

    private int ground() {
        String name = block.builtInRegistryHolder().key().identifier().getPath();
        return name.endsWith("_black") ? DARK_GROUND : name.endsWith("_red") ? RED_GROUND : WOOD_GROUND;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

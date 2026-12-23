package dev.kizuna.meridian.plaques.client;

import dev.kizuna.meridian.plaques.text.GlyphFace;
import dev.kizuna.meridian.plaques.text.GlyphInk;
import java.io.IOException;
import java.nio.ByteBuffer;
import net.minecraft.client.gui.font.providers.FreeTypeUtil;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.freetype.FT_Bitmap;
import org.lwjgl.util.freetype.FT_Face;
import org.lwjgl.util.freetype.FreeType;

/** 用游戏自带的 FreeType 读字体文件。只在渲染线程用。 */
final class FreeTypeFace implements GlyphFace {
    private ByteBuffer file;
    private FT_Face face;

    FreeTypeFace(byte[] font) throws IOException {
        file = MemoryUtil.memAlloc(font.length);
        file.put(font).flip();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer opened = stack.mallocPointer(1);
            int error;
            synchronized (FreeTypeUtil.LIBRARY_LOCK) {
                error = FreeType.FT_New_Memory_Face(FreeTypeUtil.getLibrary(), file, 0, opened);
            }
            if (error != 0) {
                MemoryUtil.memFree(file);
                file = null;
                throw new IOException("FreeType 打不开字体，错误码 " + error);
            }
            face = FT_Face.create(opened.get(0));
        }
    }

    @Override
    public boolean has(int character) {
        return face != null && FreeType.FT_Get_Char_Index(face, character) != 0;
    }

    @Override
    public GlyphInk ink(int character, int emPixels) {
        if (face == null || FreeType.FT_Set_Pixel_Sizes(face, 0, emPixels) != 0
                || FreeType.FT_Load_Char(face, character,
                        FreeType.FT_LOAD_RENDER | FreeType.FT_LOAD_NO_HINTING) != 0) {
            return null;
        }
        FT_Bitmap bitmap = face.glyph().bitmap();
        int width = bitmap.width();
        int height = bitmap.rows();
        int pitch = bitmap.pitch();
        if (width == 0 || height == 0 || pitch < width) {
            return null;
        }
        ByteBuffer pixels = bitmap.buffer(pitch * height);
        byte[] coverage = new byte[width * height];
        for (int y = 0; y < height; y++) {
            pixels.get(y * pitch, coverage, y * width, width);
        }
        return new GlyphInk(width, height, coverage);
    }

    @Override
    public void close() {
        if (face != null) {
            synchronized (FreeTypeUtil.LIBRARY_LOCK) {
                FreeType.FT_Done_Face(face);
            }
            face = null;
            MemoryUtil.memFree(file);
            file = null;
        }
    }
}

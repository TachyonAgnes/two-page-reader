package android.opengl;
/** Host-only GL boundary. No draw/shader methods: accidental rendering fails loudly. */
public final class GLES20 {
    public static final java.util.List<Integer> deletedNames = new java.util.ArrayList<>();
    public static void glViewport(int x, int y, int w, int h) {}
    public static void glDeleteTextures(int count, int[] names, int offset) { for (int i = 0; i < count; i++) deletedNames.add(names[offset + i]); }
}

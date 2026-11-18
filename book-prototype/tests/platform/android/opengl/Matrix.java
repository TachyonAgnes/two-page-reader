package android.opengl;
/** Host-only orthographic math for projection checks; does not validate rendered output. */
public final class Matrix {
    public static void orthoM(float[] a, int o, float l, float r, float b, float t, float n, float f) {
        java.util.Arrays.fill(a, o, o + 16, 0); a[o] = 2 / (r - l); a[o + 5] = 2 / (t - b); a[o + 10] = -2 / (f - n);
        a[o + 12] = -(r + l) / (r - l); a[o + 13] = -(t + b) / (t - b); a[o + 14] = -(f + n) / (f - n); a[o + 15] = 1;
    }
    public static void setIdentityM(float[] a, int o) { java.util.Arrays.fill(a, o, o + 16, 0); for (int i = 0; i < 4; i++) a[o + i * 5] = 1; }
    public static void setLookAtM(float[] a, int o, float x, float y, float z, float cx, float cy, float cz, float ux, float uy, float uz) {
        if (x != 0 || y != 0 || cx != 0 || cy != 0 || cz != 0 || ux != 0 || uy != 1 || uz != 0) throw new UnsupportedOperationException();
        setIdentityM(a, o); a[o + 14] = -z;
    }
    public static void multiplyMM(float[] result, int o, float[] a, int ao, float[] b, int bo) {
        for (int col = 0; col < 4; col++) for (int row = 0; row < 4; row++) {
            float sum = 0; for (int k = 0; k < 4; k++) sum += a[ao + k * 4 + row] * b[bo + col * 4 + k]; result[o + col * 4 + row] = sum;
        }
    }
}

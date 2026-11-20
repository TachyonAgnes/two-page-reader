package android.graphics;
public class Paint {
    public enum Style { FILL, STROKE }
    private int color;
    public Shader setShader(Shader value) { return value; }
    public void setStyle(Style value) { }
    public void setColor(int value) { color = value; }
    public int getColor() { return color; }
    public void setAlpha(int value) { }
}

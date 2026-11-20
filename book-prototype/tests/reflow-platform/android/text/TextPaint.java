package android.text;
import android.graphics.Paint;
import android.graphics.Typeface;
public class TextPaint extends Paint {
    public static TextPaint last; public int color; public float size; public Typeface typeface;
    public TextPaint(int flags) { super(flags); last=this; }
    public void setColor(int color) { this.color=color; } public void setTextSize(float size) { this.size=size; } public Typeface setTypeface(Typeface typeface) { this.typeface=typeface; return typeface; }
}

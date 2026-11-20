package android.text;
import android.graphics.Canvas;
import java.util.ArrayList;
public class StaticLayout extends Layout {
    private final int[] starts;
    private StaticLayout(CharSequence text) {
        ArrayList<Integer> lines=new ArrayList<>(); lines.add(0);
        for (int i=0;i<text.length();i++) if (text.charAt(i)=='\n') lines.add(i+1);
        starts=new int[lines.size()]; for (int i=0;i<starts.length;i++) starts[i]=lines.get(i);
    }
    public int getLineCount() { return starts.length; }
    public int getLineTop(int index) { return index*10; }
    public int getLineStart(int index) { return starts[index]; }
    public void draw(Canvas canvas) {}
    public static class Builder {
        public static float spacing;
        private final CharSequence text;
        private Builder(CharSequence text) { this.text=text; }
        public static Builder obtain(CharSequence text, int start, int end, TextPaint paint, int width) { return new Builder(text.subSequence(start,end)); }
        public Builder setAlignment(Alignment alignment) { return this; }
        public Builder setIncludePad(boolean include) { return this; }
        public Builder setLineSpacing(float extra, float multiplier) { spacing=multiplier; return this; }
        public StaticLayout build() { return new StaticLayout(text); }
    }
}

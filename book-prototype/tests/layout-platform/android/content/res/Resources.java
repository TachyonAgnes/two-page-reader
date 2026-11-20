package android.content.res;
import android.util.DisplayMetrics;
public class Resources {
    public final DisplayMetrics metrics = new DisplayMetrics();
    public final Configuration configuration = new Configuration();
    public DisplayMetrics getDisplayMetrics() { return metrics; }
    public Configuration getConfiguration() { return configuration; }
}

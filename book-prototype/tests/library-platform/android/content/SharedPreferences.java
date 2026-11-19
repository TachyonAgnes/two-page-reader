package android.content;
import java.util.Set;
public interface SharedPreferences {
    boolean contains(String key);
    String getString(String key, String def);
    Set<String> getStringSet(String key, Set<String> def);
    int getInt(String key, int def);
    float getFloat(String key, float def);
    long getLong(String key, long def);
    boolean getBoolean(String key, boolean def);
    Editor edit();
    interface Editor {
        Editor putString(String key, String value);
        Editor putStringSet(String key, Set<String> value);
        Editor putInt(String key, int value);
        Editor putFloat(String key, float value);
        Editor putLong(String key, long value);
        Editor putBoolean(String key, boolean value);
        Editor remove(String key);
        void apply();
    }
}

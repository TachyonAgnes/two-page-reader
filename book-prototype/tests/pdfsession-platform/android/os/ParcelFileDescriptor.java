package android.os;
import java.io.File;
import java.io.IOException;
public class ParcelFileDescriptor implements java.io.Closeable {
    public static final int MODE_READ_ONLY = 0x10000000;
    public static ParcelFileDescriptor open(File file, int mode) throws IOException { return new ParcelFileDescriptor(); }
    public void close() throws IOException { }
}

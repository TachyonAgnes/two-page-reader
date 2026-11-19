// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.function.BooleanSupplier;

/** Bounded local text decoding with UTF BOMs and a GB18030 fallback for Chinese TXT files. */
final class TextSource {
    static final int LIMIT = 16 * 1024 * 1024;
    private TextSource() { }
    static String read(InputStream source, int limit, BooleanSupplier active) throws IOException {
        if (source == null) throw new IOException("无法读取文件");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(); byte[] chunk = new byte[16384]; int n;
        while ((n = source.read(chunk)) != -1) {
            if (!active.getAsBoolean()) throw new InterruptedIOException("阅读内容已更换");
            if ((long)bytes.size() + n > limit) throw new IOException("文本内容过大，暂不支持");
            bytes.write(chunk, 0, n);
        }
        if (!active.getAsBoolean()) throw new InterruptedIOException("阅读内容已更换");
        byte[] data = bytes.toByteArray(); Charset encoding = StandardCharsets.UTF_8; int skip = 0;
        if (data.length >= 3 && data[0] == (byte)0xef && data[1] == (byte)0xbb && data[2] == (byte)0xbf) skip = 3;
        else if (data.length >= 2 && data[0] == (byte)0xff && data[1] == (byte)0xfe) { encoding = StandardCharsets.UTF_16LE; skip = 2; }
        else if (data.length >= 2 && data[0] == (byte)0xfe && data[1] == (byte)0xff) { encoding = StandardCharsets.UTF_16BE; skip = 2; }
        String text;
        try { text = decode(data, skip, encoding); }
        catch (CharacterCodingException invalid) {
            if (encoding != StandardCharsets.UTF_8 || skip != 0) throw new IOException("文本编码无法识别", invalid);
            try { text = decode(data, 0, Charset.forName("GB18030")); }
            catch (CharacterCodingException alsoInvalid) { throw new IOException("文本编码无法识别", alsoInvalid); }
        }
        int controls = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i); if (c == 0 || (c < 32 && c != '\n' && c != '\r' && c != '\t' && c != '\f')) controls++;
        }
        if (controls > 0 && controls * 100L > Math.max(1, text.length())) throw new IOException("文件不像可阅读的文本");
        return text.replace("\r\n", "\n").replace('\r', '\n');
    }
    private static String decode(byte[] data, int offset, Charset charset) throws CharacterCodingException {
        return charset.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(data, offset, data.length - offset)).toString();
    }
}

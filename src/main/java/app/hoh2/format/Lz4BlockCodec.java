package app.hoh2.format;

import java.io.ByteArrayOutputStream;

/** Raw LZ4 blocks, without a frame header or embedded size. */
public final class Lz4BlockCodec implements CompressionCodec {
    public byte[] decompress(byte[] input, int expectedLength) {
        if (expectedLength < 1 || expectedLength > 32 * 1024 * 1024)
            throw new FormatException("LZ4 解壓縮長度異常.");
        byte[] output = new byte[expectedLength];
        int source = 0, destination = 0;
        while (source < input.length) {
            int token = input[source++] & 255;
            int literalLength = token >>> 4;
            if (literalLength == 15) {
                int extra;
                do {
                    if (source == input.length) throw invalid();
                    extra = input[source++] & 255;
                    if (literalLength > expectedLength - extra) throw invalid();
                    literalLength += extra;
                } while (extra == 255);
            }
            if (literalLength > input.length-source || literalLength > output.length-destination) throw invalid();
            System.arraycopy(input, source, output, destination, literalLength);
            source += literalLength; destination += literalLength;
            if (source == input.length) break;
            if (source + 2 > input.length) throw invalid();
            int distance = (input[source] & 255) | ((input[source+1] & 255) << 8);
            source += 2;
            if (distance == 0 || distance > destination) throw invalid();
            int matchLength = (token & 15) + 4;
            if (matchLength == 19) {
                int extra;
                do {
                    if (source == input.length) throw invalid();
                    extra = input[source++] & 255;
                    if (matchLength > expectedLength - extra) throw invalid();
                    matchLength += extra;
                } while (extra == 255);
            }
            if (matchLength > output.length-destination) throw invalid();
            for (int i = 0; i < matchLength; i++) {
                output[destination] = output[destination-distance]; destination++;
            }
        }
        if (destination != expectedLength) throw invalid();
        return output;
    }

    /** Literal-only encoding is valid LZ4 and avoids rewriting any unedited block. */
    public byte[] compress(byte[] raw) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(raw.length + raw.length/255 + 2);
        out.write(Math.min(raw.length,15) << 4);
        if (raw.length >= 15) {
            int remaining = raw.length-15;
            while (remaining >= 255) { out.write(255); remaining -= 255; }
            out.write(remaining);
        }
        out.writeBytes(raw);
        return out.toByteArray();
    }
    private FormatException invalid() { return new FormatException("LZ4 區塊內容或長度不符."); }
}

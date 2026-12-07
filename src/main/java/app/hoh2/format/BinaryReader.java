package app.hoh2.format;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

public final class BinaryReader {
    private final byte[] data;
    private int position;

    public BinaryReader(byte[] data) { this.data = data; }
    public int position() { return position; }
    public int remaining() { return data.length - position; }
    public byte[] slice(int start, int end) { return Arrays.copyOfRange(data, start, end); }
    public byte[] readBytes(int length) {
        if (length < 0 || length > remaining()) throw new FormatException("資料截斷或長度錯誤.");
        byte[] value = slice(position, position + length);
        position += length;
        return value;
    }
    public int readUnsignedByte() { return readBytes(1)[0] & 255; }
    public int readUnsignedShort() { return buffer(2).getShort() & 65535; }
    public int readInt() { return buffer(4).getInt(); }
    public long readLong() { return buffer(8).getLong(); }
    public float readFloat() { return buffer(4).getFloat(); }
    public double readDouble() { return buffer(8).getDouble(); }
    private ByteBuffer buffer(int length) { return ByteBuffer.wrap(readBytes(length)).order(ByteOrder.LITTLE_ENDIAN); }
    public String readCString() {
        int end = position;
        while (end < data.length && data[end] != 0) end++;
        if (end == data.length) throw new FormatException("字串缺少結束標記.");
        byte[] bytes = readBytes(end-position); readUnsignedByte();
        try {
            return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException exception) { throw new FormatException("字串不是有效 UTF-8."); }
    }
}

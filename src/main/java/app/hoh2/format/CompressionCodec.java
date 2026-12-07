package app.hoh2.format;

public interface CompressionCodec {
    byte[] decompress(byte[] compressed, int expectedLength);
    byte[] compress(byte[] raw);
}

package com.me.master.waitingScreenPlugin.network;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

public class PacketBuf {

    private final ByteArrayOutputStream baos = new ByteArrayOutputStream();

    public PacketBuf writeBoolean(boolean value) {
        baos.write(value ? 1 : 0);
        return this;
    }

    public PacketBuf writeVarInt(int value) {
        while ((value & ~0x7F) != 0) {
            baos.write((value & 0x7F) | 0x80);
            value >>>= 7;
        }
        baos.write(value);
        return this;
    }

    public PacketBuf writeString(String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        writeVarInt(bytes.length);
        baos.writeBytes(bytes);
        return this;
    }

    public PacketBuf writeFloat(float value) {
        int bits = Float.floatToIntBits(value);
        baos.write((bits >> 24) & 0xFF);
        baos.write((bits >> 16) & 0xFF);
        baos.write((bits >> 8) & 0xFF);
        baos.write(bits & 0xFF);
        return this;
    }

    public PacketBuf writeBytes(byte[] bytes, int offset, int length) {
        baos.write(bytes, offset, length);
        return this;
    }

    public byte[] toByteArray() {
        return baos.toByteArray();
    }
}
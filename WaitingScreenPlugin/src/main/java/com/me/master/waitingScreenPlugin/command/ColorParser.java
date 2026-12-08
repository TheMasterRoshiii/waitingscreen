package com.me.master.waitingScreenPlugin.command;

public class ColorParser {
    public static int parse(String raw) {
        String s = raw.trim();
        boolean hex = false;
        if (s.startsWith("#")) { s = s.substring(1); hex = true; }
        if (s.startsWith("0x") || s.startsWith("0X")) { s = s.substring(2); hex = true; }
        int v;
        if (hex) {
            v = (int) Long.parseLong(s, 16);
            if (s.length() <= 6 || (v & 0xFF000000) == 0) v |= 0xFF000000;
        } else {
            v = (int) Long.parseLong(s, 10);
            if ((v & 0xFF000000) == 0) v |= 0xFF000000;
        }
        return v;
    }
}
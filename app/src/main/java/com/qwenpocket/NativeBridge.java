package com.qwenpocket;
public final class NativeBridge {
    static { System.loadLibrary("qwenpocket"); }
    public static native String status();
    private NativeBridge() {}
}
